package com.portfolio.notification.service;

import com.portfolio.notification.channel.TransientSendException;
import com.portfolio.notification.domain.*;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Template Method: порядок шагов фиксирован, детали реализует наследник. */
public abstract class AbstractNotificationPipeline {
    protected final NotificationRepository repository;

    protected AbstractNotificationPipeline(NotificationRepository repository) {
        this.repository = repository;
    }

    public final void process(UUID id) {
        Notification n = repository.findById(id).orElse(null);
        if (n == null || n.isFinished()) {
            return;
        }
        UserPreference user = findUser(n.getRecipientId());
        if (user == null || !user.isEnabled(n.getChannel()) || isBlank(user.contactFor(n.getChannel()))) {
            finish(n, Status.SKIPPED, "Канал отключён или нет контакта");
            return;
        }
        Instant quietUntil = n.getPriority() == Priority.HIGH ? null : user.quietUntil(Instant.now());
        if (quietUntil != null) {
            defer(n, quietUntil, "Тихие часы");
            return;
        }
        if (!deduplicate(n)) {
            return;
        }
        boolean sent = false;
        try {
            Message message = render(n);
            Duration wait = acquireRateLimit(n);
            if (!wait.isZero()) {
                defer(n, Instant.now().plus(wait), "Превышен лимит отправки");
                return;
            }
            dispatch(n, user.contactFor(n.getChannel()), message);
            sent = true;
        } catch (TransientSendException | CallNotPermittedException e) {
            onTransientFailure(n, e.getMessage());
        } catch (RuntimeException e) {
            onFatalFailure(n, e.getMessage());
        } finally {
            if (!sent) {
                releaseDeduplication(n);
            }
        }
        if (sent) {
            onSent(n);
        }
    }

    protected final void finish(Notification n, Status status, String reason) {
        n.changeStatus(status, reason);
        repository.save(n);
    }

    protected final void defer(Notification n, Instant until, String reason) {
        n.scheduleAt(until, reason);
        repository.save(n);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    protected abstract UserPreference findUser(String userId);

    protected abstract boolean deduplicate(Notification n);

    protected abstract void releaseDeduplication(Notification n);

    protected abstract Message render(Notification n);

    protected abstract Duration acquireRateLimit(Notification n);

    protected abstract void dispatch(Notification n, String contact, Message message);

    protected abstract void onSent(Notification n);

    protected abstract void onTransientFailure(Notification n, String error);

    protected abstract void onFatalFailure(Notification n, String error);

    public record Message(String subject, String body) {
    }
}
