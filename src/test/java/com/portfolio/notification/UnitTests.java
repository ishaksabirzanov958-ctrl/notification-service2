package com.portfolio.notification;

import com.portfolio.notification.domain.QuietHours;
import com.portfolio.notification.service.DedupKey;
import com.portfolio.notification.service.TemplateRenderer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UnitTests {
    private static final LocalTime START = LocalTime.of(23, 0);
    private static final LocalTime END = LocalTime.of(7, 0);

    @Test
    void quietBeforeMidnightEndsNextMorning() {
        var until = QuietHours.endIfQuiet(Instant.parse("2027-01-01T23:30:00Z"), START, END, ZoneOffset.UTC);
        assertEquals(Instant.parse("2027-01-02T07:00:00Z"), until);
    }

    @Test
    void daytimeIsNotQuiet() {
        assertNull(QuietHours.endIfQuiet(Instant.parse("2027-01-01T12:00:00Z"), START, END, ZoneOffset.UTC));
    }

    @Test
    void dedupKeyDependsOnEveryPart() {
        assertEquals(DedupKey.of("evt", "user"), DedupKey.of("evt", "user"));
        assertNotEquals(DedupKey.of("evt", "user1"), DedupKey.of("evt", "user2"));
    }

    @Test
    void htmlIsEscapedInEmails() {
        String result = new TemplateRenderer().render("<p>${name}</p>", Map.of("name", "<script>"), true);
        assertEquals("<p>&lt;script&gt;</p>", result);
    }
}
