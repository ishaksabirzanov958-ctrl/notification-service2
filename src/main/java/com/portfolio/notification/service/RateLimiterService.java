package com.portfolio.notification.service;

import com.portfolio.notification.domain.Channel;
import com.portfolio.notification.domain.Notification;
import com.portfolio.notification.domain.Priority;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Token Bucket в Redis: лимит на провайдера и на пользователя. */
@Service
public class RateLimiterService {
    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> script = new DefaultRedisScript<>();

    public RateLimiterService(StringRedisTemplate redis) {
        this.redis = redis;
        script.setLocation(new ClassPathResource("token-bucket.lua"));
        script.setResultType(Long.class);
    }

    /** Возвращает Duration.ZERO, если можно отправлять, иначе время ожидания. */
    public Duration acquire(Notification n) {
        List<String> keys = new ArrayList<>();
        List<String> args = new ArrayList<>();

        add(keys, args, "rate:provider:" + n.getChannel(), 30, Duration.ofSeconds(1));
        // повторные попытки не расходуют лимит пользователя
        if (n.getAttempts() == 0) {
            if (n.getChannel() == Channel.SMS) {
                add(keys, args, "rate:sms:" + n.getRecipientId(), 5, Duration.ofHours(1));
            }
            if (n.getChannel() == Channel.EMAIL && n.getPriority() == Priority.LOW) {
                add(keys, args, "rate:marketing:" + n.getRecipientId(), 1, Duration.ofDays(1));
            }
        }
        Long waitMs = redis.execute(script, keys, args.toArray());
        return Duration.ofMillis(waitMs);
    }

    private void add(List<String> keys, List<String> args, String key, int capacity, Duration period) {
        keys.add(key);
        args.add(Integer.toString(capacity));
        args.add(Long.toString(period.toMillis()));
    }
}
