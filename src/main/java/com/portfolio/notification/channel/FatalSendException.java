package com.portfolio.notification.channel;

public class FatalSendException extends RuntimeException {
    public FatalSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
