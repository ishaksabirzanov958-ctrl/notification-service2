package com.portfolio.notification.channel;

import com.portfolio.notification.domain.Channel;

/** Strategy: у каждого канала своя реализация отправки. */
public interface ChannelSender {
    Channel channel();

    void send(String contact, String subject, String body);

    /** Тестовые контакты, чтобы проверить retry и DLQ прямо из Swagger. */
    static void simulateFailure(String contact) {
        if (contact.contains("fail-temp")) {
            throw new TransientSendException("Имитация временной ошибки провайдера", null);
        }
        if (contact.contains("fail-fatal")) {
            throw new FatalSendException("Имитация фатальной ошибки: неверный получатель", null);
        }
    }
}
