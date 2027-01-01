package com.portfolio.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties("app")
public record AppProperties(List<Duration> retryDelays, String mailFrom, String telegramToken) {
}
