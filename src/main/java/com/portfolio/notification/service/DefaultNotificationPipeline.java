package com.portfolio.notification.service;

import com.portfolio.notification.channel.ChannelSender;
import com.portfolio.notification.channel.FatalSendException;
import com.portfolio.notification.channel.SenderFactory;
import com.portfolio.notification.config.AppProperties;
import com.portfolio.notification.domain.*;
import com.portfolio.notification.messaging.NotificationPublisher;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class DefaultNotificationPipeline extends AbstractNotificationPipeline {
    private static final String FALLBACK_SUFFIX = ":fallback";

    private final UserPreferenceRepository preferences;
    private final TemplateRepository templates;
    private final DeduplicationService deduplication;
    private final TemplateRenderer renderer;
    private final RateLimiterService rateLimiter;
    private final SenderFactory senders;
    private final CircuitBreakerRegistry breakers;
    private final NotificationPublisher publisher;
    private final AppProperties properties;
    private final MeterRegistry metrics;

    public DefaultNotificationPipeline(NotificationRepository repository, UserPreferenceRepository preferences,
                                       TemplateRepository templates, DeduplicationService deduplication,
                                       TemplateRenderer renderer, RateLimiterService rateLimiter,
                                       SenderFactory senders, CircuitBreakerRegistry breakers,
                                       NotificationPublisher publisher, AppProperties properties,
                                       MeterRegistry metrics) {
        super(repository);
        this.preferences = preferences;
        this.templates = templates;
        this.deduplication = deduplication;
        this.renderer = renderer;
        this.rateLimiter = rateLimiter;
        this.senders = senders;
        this.breakers = breakers;
        this.publisher = publisher;
        this.properties = properties;
        this.metrics = metrics;
    }

    @Override
    protected UserPreference findUser(String userId) {
        return preferences.findById(userId).orElse(null);
    }

    @Override
    protected boolean deduplicate(Notification n) {
        if (deduplication.acquire(n)) {
            return true;
        }
        if (deduplication.alreadySent(n)) {
            finish(n, Status.SENT, null);
        } else {
            defer(n, Instant.now().plusSeconds(60), "Уже обрабатывается");
        }
        return false;
    }

    @Override
    protected void releaseDeduplication(Notification n) {
        deduplication.release(n);
    }

    @Override
    protected Message render(Notification n) {
        MessageTemplate t = templates
                .findFirstByCodeAndChannelOrderByRevisionDesc(n.getTemplateCode(), n.getChannel())
                .orElseThrow(() -> new FatalSendException("Шаблон не найден", null));
        String subject = t.getSubject() == null ? null : renderer.render(t.getSubject(), n.getTemplateData(), false);
        String body = renderer.render(t.getBody(), n.getTemplateData(), n.getChannel() == Channel.EMAIL);
        return new Message(subject, body);
    }

    @Override
    protected Duration acquireRateLimit(Notification n) {
        Duration wait = rateLimiter.acquire(n);
        if (!wait.isZero()) {
            metrics.counter("rate_limiter_throttled", "channel", n.getChannel().name()).increment();
        }
        return wait;
    }

    @Override
    protected void dispatch(Notification n, String contact, Message message) {
        ChannelSender sender = senders.get(n.getChannel());
        metrics.timer("notification_dispatch_latency", "channel", n.getChannel().name()).record(() ->
                breakers.circuitBreaker(n.getChannel().name())
                        .executeRunnable(() -> sender.send(contact, message.subject(), message.body())));
    }

    @Override
    protected void onSent(Notification n) {
        deduplication.markSent(n);
        n.addAttempt();
        finish(n, Status.SENT, null);
        count(n, "sent");
    }

    @Override
    protected void onTransientFailure(Notification n, String error) {
        n.addAttempt();
        // срочное сообщение сразу уводим на резервный канал, не дожидаясь повторов
        if (n.getPriority() == Priority.HIGH && fallback(n)) {
            finish(n, Status.FAILED, error + " (отправлено через резервный канал)");
            count(n, "failed");
            return;
        }
        if (n.getAttempts() <= properties.retryDelays().size()) {
            finish(n, Status.RETRYING, error);
            publisher.publishRetry(n, n.getAttempts());
        } else {
            toDlq(n, error);
            fallback(n);
        }
    }

    @Override
    protected void onFatalFailure(Notification n, String error) {
        n.addAttempt();
        toDlq(n, error);
    }

    private void toDlq(Notification n, String error) {
        finish(n, Status.FAILED, error);
        publisher.publishDlq(n, error);
        metrics.counter("notification_dlq", "channel", n.getChannel().name()).increment();
        count(n, "failed");
    }

    /** Резервный канал для всех - EMAIL (для самого EMAIL - TELEGRAM). */
    private boolean fallback(Notification n) {
        if (n.getIdempotencyKey().endsWith(FALLBACK_SUFFIX)) {
            return false;
        }
        Channel reserve = n.getChannel() == Channel.EMAIL ? Channel.TELEGRAM : Channel.EMAIL;
        String key = n.getIdempotencyKey() + FALLBACK_SUFFIX;
        UserPreference user = findUser(n.getRecipientId());
        if (user == null || !user.isEnabled(reserve) || user.contactFor(reserve) == null
                || templates.findFirstByCodeAndChannelOrderByRevisionDesc(n.getTemplateCode(), reserve).isEmpty()) {
            return false;
        }
        if (repository.findByIdempotencyKeyAndChannel(key, reserve).isPresent()) {
            return true;
        }
        Notification copy = repository.save(Notification.create(n.getRecipientId(), reserve, n.getPriority(),
                n.getTemplateCode(), n.getTemplateData(), key));
        publisher.publish(copy);
        return true;
    }

    private void count(Notification n, String result) {
        metrics.counter("notification_delivery", "channel", n.getChannel().name(), "result", result).increment();
    }
}
