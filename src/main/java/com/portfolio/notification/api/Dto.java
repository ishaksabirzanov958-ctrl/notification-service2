package com.portfolio.notification.api;

import com.portfolio.notification.domain.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Dto {
    private Dto() {
    }

    public record SendRequest(
            @Schema(example = "usr_demo") @NotBlank @Size(max = 100) String recipientId,
            @Schema(example = "EMAIL") @NotNull Channel channel,
            @Schema(example = "HIGH") @NotNull Priority priority,
            @Schema(example = "BOOKING_CONFIRMATION") @NotBlank String templateCode,
            @Schema(example = "{\"bookingId\":\"BK-1\",\"customerName\":\"Алексей\",\"totalAmount\":\"1500 KGS\"}")
            @NotNull Map<String, String> templateData,
            @Schema(example = "evt_booking_1") @NotBlank @Size(max = 180) String idempotencyKey) {
    }

    public record SendResponse(UUID trackingId, Status status, Instant submittedAt) {
    }

    public record NotificationView(UUID trackingId, Channel channel, String templateCode, Status status,
                                   int deliveryAttempts, String lastError, Instant updatedAt) {
        static NotificationView of(Notification n) {
            return new NotificationView(n.getId(), n.getChannel(), n.getTemplateCode(), n.getStatus(),
                    n.getAttempts(), n.getLastError(), n.getUpdatedAt());
        }
    }

    public record HistoryResponse(List<NotificationView> content, int pageNumber, int pageSize, long totalElements) {
    }

    public record QuietHoursDto(boolean enabled,
                                @Schema(example = "23:00") String startTime,
                                @Schema(example = "07:00") String endTime,
                                @Schema(example = "Asia/Bishkek") String timezone) {
    }

    public record ContactsDto(@Schema(example = "demo@example.com") String email,
                              @Schema(example = "+996700000000") String phone,
                              @Schema(example = "123456") String telegramChatId,
                              @Schema(example = "demo-token") String pushToken) {
    }

    public record PreferencesRequest(
            @Schema(example = "{\"EMAIL\":true,\"SMS\":true,\"TELEGRAM\":true}")
            @NotNull Map<Channel, Boolean> channels,
            @NotNull @Valid ContactsDto contacts,
            QuietHoursDto quietHours) {
    }

    public record TemplateRequest(
            @Schema(example = "WELCOME") @NotBlank @Size(max = 100) String code,
            @Schema(example = "EMAIL") @NotNull Channel channel,
            @Schema(example = "Добро пожаловать, ${name}") @Size(max = 255) String subject,
            @Schema(example = "<h1>Привет, ${name}!</h1>") @NotBlank String body) {
    }

    public record TemplateResponse(Long id, int revision) {
    }
}
