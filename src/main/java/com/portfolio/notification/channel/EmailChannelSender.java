package com.portfolio.notification.channel;

import com.portfolio.notification.config.AppProperties;
import com.portfolio.notification.domain.Channel;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
public class EmailChannelSender implements ChannelSender {
    private final JavaMailSender mailSender;
    private final String from;

    public EmailChannelSender(JavaMailSender mailSender, AppProperties properties) {
        this.mailSender = mailSender;
        this.from = properties.mailFrom();
    }

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public void send(String contact, String subject, String body) {
        ChannelSender.simulateFailure(contact);
        try {
            new InternetAddress(contact).validate();
        } catch (AddressException e) {
            throw new FatalSendException("Неверный email: " + contact, e);
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from);
            helper.setTo(contact);
            helper.setSubject(subject == null ? "Уведомление" : subject);
            helper.setText(body, true);
            mailSender.send(message);
        } catch (MessagingException | MailException e) {
            throw new TransientSendException("SMTP недоступен: " + e.getMessage(), e);
        }
    }
}
