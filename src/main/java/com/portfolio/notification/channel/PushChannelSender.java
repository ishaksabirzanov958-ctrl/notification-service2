package com.portfolio.notification.channel;

import com.portfolio.notification.domain.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Заглушка: вместо настоящего провайдера пишет сообщение в лог. */
@Component
public class PushChannelSender implements ChannelSender {
    private static final Logger log = LoggerFactory.getLogger(PushChannelSender.class);

    @Override
    public Channel channel() {
        return Channel.PUSH;
    }

    @Override
    public void send(String contact, String subject, String body) {
        ChannelSender.simulateFailure(contact);
        log.info("[MOCK PUSH] to={} text={}", contact, body);
    }
}
