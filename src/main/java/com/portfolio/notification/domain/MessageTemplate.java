package com.portfolio.notification.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "templates")
public class MessageTemplate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String code;
    @Enumerated(EnumType.STRING)
    private Channel channel;
    private int revision;
    private String subject;
    private String body;

    protected MessageTemplate() {
    }

    public MessageTemplate(String code, Channel channel, int revision, String subject, String body) {
        this.code = code;
        this.channel = channel;
        this.revision = revision;
        this.subject = subject;
        this.body = body;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public Channel getChannel() { return channel; }
    public int getRevision() { return revision; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
}
