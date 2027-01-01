package com.portfolio.notification.channel;

import com.portfolio.notification.domain.Channel;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Factory: новый канал = новый класс ChannelSender, этот код менять не нужно. */
@Component
public class SenderFactory {
    private final Map<Channel, ChannelSender> senders;

    public SenderFactory(List<ChannelSender> list) {
        this.senders = list.stream().collect(Collectors.toMap(ChannelSender::channel, Function.identity()));
    }

    public ChannelSender get(Channel channel) {
        ChannelSender sender = senders.get(channel);
        if (sender == null) {
            throw new FatalSendException("Канал не поддерживается: " + channel, null);
        }
        return sender;
    }
}
