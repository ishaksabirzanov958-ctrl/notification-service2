package com.portfolio.notification.channel;

public class TransientSendException extends RuntimeException {
    public TransientSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
