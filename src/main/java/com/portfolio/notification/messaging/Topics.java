package com.portfolio.notification.messaging;

public final class Topics {
    public static final String HIGH = "notifications.direct.high";
    public static final String NORMAL = "notifications.direct";
    public static final String RETRY_1 = "notifications.retry.1m";
    public static final String RETRY_2 = "notifications.retry.10m";
    public static final String RETRY_3 = "notifications.retry.1h";
    public static final String DLQ = "notifications.dlq";

    private Topics() {
    }
}
