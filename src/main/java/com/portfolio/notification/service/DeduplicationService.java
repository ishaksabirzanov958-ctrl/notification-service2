package com.portfolio.notification.service;

import com.portfolio.notification.domain.Notification;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class DeduplicationService {
    private static final String PROCESSING = "PROCESSING";
    private static final String SENT = "SENT";
    private final StringRedisTemplate redis;

    public DeduplicationService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** SET NX EX: только один consumer получает право отправки. */
    public boolean acquire(Notification n) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(n), PROCESSING, Duration.ofMinutes(1)));
    }

    public boolean alreadySent(Notification n) {
        return SENT.equals(redis.opsForValue().get(key(n)));
    }

    public void markSent(Notification n) {
        redis.opsForValue().set(key(n), SENT, Duration.ofHours(24));
    }

    public void release(Notification n) {
        redis.delete(key(n));
    }

    private String key(Notification n) {
        return "dedup:" + DedupKey.of(n.getIdempotencyKey(), n.getRecipientId(),
                n.getChannel().name(), n.getTemplateCode());
    }
}
