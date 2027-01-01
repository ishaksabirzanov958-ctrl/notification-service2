package com.portfolio.notification.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;

@Entity
@Table(name = "user_preferences")
public class UserPreference {
    @Id
    private String userId;
    private String email;
    private String phone;
    private String telegramChatId;
    private String pushToken;
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<Channel, Boolean> channels;
    private boolean quietEnabled;
    private LocalTime quietStart;
    private LocalTime quietEnd;
    private String timezone;

    protected UserPreference() {
    }

    public UserPreference(String userId, String email, String phone, String telegramChatId, String pushToken,
                          Map<Channel, Boolean> channels, boolean quietEnabled,
                          LocalTime quietStart, LocalTime quietEnd, String timezone) {
        this.userId = userId;
        this.email = email;
        this.phone = phone;
        this.telegramChatId = telegramChatId;
        this.pushToken = pushToken;
        this.channels = channels;
        this.quietEnabled = quietEnabled;
        this.quietStart = quietStart;
        this.quietEnd = quietEnd;
        this.timezone = timezone;
    }

    public boolean isEnabled(Channel channel) {
        return Boolean.TRUE.equals(channels.get(channel));
    }

    public String contactFor(Channel channel) {
        return switch (channel) {
            case EMAIL -> email;
            case SMS -> phone;
            case TELEGRAM -> telegramChatId;
            case PUSH -> pushToken;
        };
    }

    /** Когда закончатся «тихие часы», или null, если сейчас отправлять можно. */
    public Instant quietUntil(Instant now) {
        if (!quietEnabled) {
            return null;
        }
        return QuietHours.endIfQuiet(now, quietStart, quietEnd, ZoneId.of(timezone));
    }
}
