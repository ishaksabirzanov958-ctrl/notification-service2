package com.portfolio.notification.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    private UUID id;
    private String recipientId;
    @Enumerated(EnumType.STRING)
    private Channel channel;
    @Enumerated(EnumType.STRING)
    private Priority priority;
    private String templateCode;
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> templateData;
    private String idempotencyKey;
    @Enumerated(EnumType.STRING)
    private Status status;
    private int attempts;
    private String lastError;
    private Instant nextAttemptAt;
    private Instant createdAt;
    private Instant updatedAt;

    protected Notification() {
    }

    public static Notification create(String recipientId, Channel channel, Priority priority,
                                      String templateCode, Map<String, String> data, String idempotencyKey) {
        Notification n = new Notification();
        n.id = UUID.randomUUID();
        n.recipientId = recipientId;
        n.channel = channel;
        n.priority = priority;
        n.templateCode = templateCode;
        n.templateData = data;
        n.idempotencyKey = idempotencyKey;
        n.status = Status.QUEUED;
        n.createdAt = Instant.now();
        n.updatedAt = n.createdAt;
        return n;
    }

    public void changeStatus(Status newStatus, String error) {
        status = newStatus;
        lastError = error != null && error.length() > 1000 ? error.substring(0, 1000) : error;
        nextAttemptAt = null;
        updatedAt = Instant.now();
    }

    public void scheduleAt(Instant when, String reason) {
        changeStatus(Status.SCHEDULED, reason);
        nextAttemptAt = when;
    }

    public void addAttempt() {
        attempts++;
    }

    public void resetAttempts() {
        attempts = 0;
    }

    public boolean isFinished() {
        return status == Status.SENT || status == Status.FAILED || status == Status.SKIPPED;
    }

    public UUID getId() { return id; }
    public String getRecipientId() { return recipientId; }
    public Channel getChannel() { return channel; }
    public Priority getPriority() { return priority; }
    public String getTemplateCode() { return templateCode; }
    public Map<String, String> getTemplateData() { return templateData; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Status getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getUpdatedAt() { return updatedAt; }
}
