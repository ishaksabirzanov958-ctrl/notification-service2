package com.portfolio.notification.messaging;

import com.portfolio.notification.config.AppProperties;
import com.portfolio.notification.domain.Notification;
import com.portfolio.notification.domain.NotificationRepository;
import com.portfolio.notification.domain.Priority;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class NotificationPublisher {
    public static final String NOT_BEFORE = "not-before";
    private static final Logger log = LoggerFactory.getLogger(NotificationPublisher.class);
    private static final List<String> RETRY_TOPICS = List.of(Topics.RETRY_1, Topics.RETRY_2, Topics.RETRY_3);

    private final KafkaTemplate<String, String> kafka;
    private final NotificationRepository repository;
    private final AppProperties properties;

    public NotificationPublisher(KafkaTemplate<String, String> kafka, NotificationRepository repository,
                                 AppProperties properties) {
        this.kafka = kafka;
        this.repository = repository;
        this.properties = properties;
    }

    public void publish(Notification n) {
        String topic = n.getPriority() == Priority.HIGH ? Topics.HIGH : Topics.NORMAL;
        send(n, new ProducerRecord<>(topic, n.getRecipientId(), n.getId().toString()));
    }

    /** attempt начинается с 1. */
    public void publishRetry(Notification n, int attempt) {
        var record = new ProducerRecord<>(RETRY_TOPICS.get(attempt - 1), n.getRecipientId(), n.getId().toString());
        long notBefore = Instant.now().plus(properties.retryDelays().get(attempt - 1)).toEpochMilli();
        record.headers().add(NOT_BEFORE, Long.toString(notBefore).getBytes(StandardCharsets.UTF_8));
        send(n, record);
    }

    public void publishDlq(Notification n, String error) {
        var record = new ProducerRecord<>(Topics.DLQ, n.getRecipientId(), n.getId().toString());
        record.headers().add("error", String.valueOf(error).getBytes(StandardCharsets.UTF_8));
        try {
            kafka.send(record).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            // статус FAILED уже сохранён в базе, сообщение не потеряется
            log.error("Не удалось записать {} в DLQ", n.getId(), e);
        }
    }

    private void send(Notification n, ProducerRecord<String, String> record) {
        try {
            kafka.send(record).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("Kafka недоступна, {} будет отправлено планировщиком", n.getId(), e);
            n.scheduleAt(Instant.now().plusSeconds(30), "Kafka недоступна");
            repository.save(n);
        }
    }
}
