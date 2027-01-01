CREATE TABLE templates (
    id            BIGSERIAL PRIMARY KEY,
    code          VARCHAR(100) NOT NULL,
    channel       VARCHAR(20)  NOT NULL,
    revision      INT          NOT NULL,
    subject       VARCHAR(255),
    body          TEXT         NOT NULL,
    UNIQUE (code, channel, revision)
);

CREATE TABLE user_preferences (
    user_id          VARCHAR(100) PRIMARY KEY,
    email            VARCHAR(255),
    phone            VARCHAR(50),
    telegram_chat_id VARCHAR(100),
    push_token       VARCHAR(255),
    channels         JSONB        NOT NULL,
    quiet_enabled    BOOLEAN      NOT NULL,
    quiet_start      TIME,
    quiet_end        TIME,
    timezone         VARCHAR(60)
);

CREATE TABLE notifications (
    id              UUID PRIMARY KEY,
    recipient_id    VARCHAR(100) NOT NULL,
    channel         VARCHAR(20)  NOT NULL,
    priority        VARCHAR(10)  NOT NULL,
    template_code   VARCHAR(100) NOT NULL,
    template_data   JSONB        NOT NULL,
    idempotency_key VARCHAR(200) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    attempts        INT          NOT NULL,
    last_error      VARCHAR(1000),
    next_attempt_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    UNIQUE (idempotency_key, channel)
);

CREATE INDEX idx_notifications_recipient ON notifications (recipient_id, created_at DESC);
CREATE INDEX idx_notifications_scheduled ON notifications (status, next_attempt_at);

INSERT INTO templates (code, channel, revision, subject, body) VALUES
('BOOKING_CONFIRMATION', 'EMAIL', 1, 'Ваше бронирование #${bookingId} подтверждено',
 '<h1>Здравствуйте, ${customerName}!</h1><p>Сумма: ${totalAmount}</p>'),
('OTP_CODE', 'SMS', 1, NULL, 'Ваш код: ${code}'),
('OTP_CODE', 'EMAIL', 1, 'Код подтверждения', '<p>Ваш код: <b>${code}</b></p>'),
('OTP_CODE', 'TELEGRAM', 1, NULL, 'Ваш код: ${code}'),
('OTP_CODE', 'PUSH', 1, 'Код подтверждения', 'Ваш код: ${code}');

INSERT INTO user_preferences (user_id, email, phone, telegram_chat_id, push_token, channels, quiet_enabled) VALUES
('usr_demo', 'demo@example.com', '+996700000000', '123456', 'demo-token',
 '{"EMAIL": true, "SMS": true, "TELEGRAM": true, "PUSH": true}', FALSE);
