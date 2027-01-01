package com.portfolio.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SendFlowTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.8.1");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired
    TestRestTemplate rest;

    @Test
    void smsGoesThroughKafkaAndBecomesSent() {
        var request = Map.of("recipientId", "usr_demo", "channel", "SMS", "priority", "HIGH",
                "templateCode", "OTP_CODE", "templateData", Map.of("code", "1234"), "idempotencyKey", "it-1");

        var first = rest.postForObject("/api/v1/notifications/send", request, Map.class);
        var second = rest.postForObject("/api/v1/notifications/send", request, Map.class);
        assertEquals(first.get("trackingId"), second.get("trackingId"));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertEquals("SENT",
                rest.getForObject("/api/v1/notifications/" + first.get("trackingId"), Map.class).get("status")));
    }
}
