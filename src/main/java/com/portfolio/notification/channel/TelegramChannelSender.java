package com.portfolio.notification.channel;

import com.portfolio.notification.config.AppProperties;
import com.portfolio.notification.domain.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

/** Без TELEGRAM_BOT_TOKEN работает как заглушка и только пишет в лог. */
@Component
public class TelegramChannelSender implements ChannelSender {
    private static final Logger log = LoggerFactory.getLogger(TelegramChannelSender.class);
    private final String token;
    private final RestClient client;

    public TelegramChannelSender(AppProperties properties) {
        this.token = properties.telegramToken();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().requestFactory(factory).baseUrl("https://api.telegram.org").build();
    }

    @Override
    public Channel channel() {
        return Channel.TELEGRAM;
    }

    @Override
    public void send(String contact, String subject, String body) {
        ChannelSender.simulateFailure(contact);
        if (token == null || token.isBlank()) {
            log.info("[MOCK TELEGRAM] chat={} text={}", contact, body);
            return;
        }
        try {
            client.post()
                    .uri("/bot{token}/sendMessage", token)
                    .body(Map.of("chat_id", contact, "text", body))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw new TransientSendException("Telegram: слишком много запросов", e);
        } catch (HttpClientErrorException e) {
            throw new FatalSendException("Telegram отклонил запрос: " + e.getStatusCode(), null);
        } catch (RestClientException e) {
            // текст исходной ошибки содержит URL с токеном, поэтому его не сохраняем
            throw new TransientSendException("Telegram недоступен", null);
        }
    }
}
