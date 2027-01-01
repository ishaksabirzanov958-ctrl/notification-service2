package com.portfolio.notification.service;

import com.portfolio.notification.domain.NotificationRepository;
import com.portfolio.notification.domain.Status;
import com.portfolio.notification.messaging.NotificationPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Возвращает в Kafka отложенные сообщения (тихие часы, лимиты). */
@Component
public class ScheduledDispatcher {
    private final NotificationRepository repository;
    private final NotificationPublisher publisher;

    public ScheduledDispatcher(NotificationRepository repository, NotificationPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelay = 5000)
    public void dispatchDue() {
        for (var n : repository.findTop100ByStatusAndNextAttemptAtBefore(Status.SCHEDULED, Instant.now())) {
            n.changeStatus(Status.QUEUED, null);
            repository.save(n);
            publisher.publish(n);
        }
    }
}
