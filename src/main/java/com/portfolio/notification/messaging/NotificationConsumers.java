package com.portfolio.notification.messaging;

import com.portfolio.notification.service.AbstractNotificationPipeline;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

@Component
public class NotificationConsumers {
    private final AbstractNotificationPipeline pipeline;

    public NotificationConsumers(AbstractNotificationPipeline pipeline) {
        this.pipeline = pipeline;
    }

    @KafkaListener(id = "high", topics = Topics.HIGH, concurrency = "3")
    public void high(ConsumerRecord<String, String> record, Acknowledgment ack) {
        handle(record, ack);
    }

    @KafkaListener(id = "normal", topics = Topics.NORMAL)
    public void normal(ConsumerRecord<String, String> record, Acknowledgment ack) {
        handle(record, ack);
    }

    // У каждого retry-топика свой consumer, чтобы часовая задержка не тормозила минутную
    @KafkaListener(id = "retry-1", topics = Topics.RETRY_1)
    public void retry1(ConsumerRecord<String, String> record, Acknowledgment ack) {
        handleDelayed(record, ack);
    }

    @KafkaListener(id = "retry-2", topics = Topics.RETRY_2)
    public void retry2(ConsumerRecord<String, String> record, Acknowledgment ack) {
        handleDelayed(record, ack);
    }

    @KafkaListener(id = "retry-3", topics = Topics.RETRY_3)
    public void retry3(ConsumerRecord<String, String> record, Acknowledgment ack) {
        handleDelayed(record, ack);
    }

    private void handleDelayed(ConsumerRecord<String, String> record, Acknowledgment ack) {
        var header = record.headers().lastHeader(NotificationPublisher.NOT_BEFORE);
        if (header != null) {
            long wait = Long.parseLong(new String(header.value(), StandardCharsets.UTF_8)) - System.currentTimeMillis();
            if (wait > 0) {
                // ждём без блокировки потока и вернёмся к этому же сообщению
                ack.nack(Duration.ofMillis(Math.min(wait, 30_000)));
                return;
            }
        }
        handle(record, ack);
    }

    private void handle(ConsumerRecord<String, String> record, Acknowledgment ack) {
        pipeline.process(UUID.fromString(record.value()));
        ack.acknowledge();
    }
}
