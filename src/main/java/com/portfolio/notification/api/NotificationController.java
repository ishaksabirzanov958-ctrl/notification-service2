package com.portfolio.notification.api;

import com.portfolio.notification.api.Dto.*;
import com.portfolio.notification.domain.*;
import com.portfolio.notification.messaging.NotificationPublisher;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Уведомления")
public class NotificationController {
    private final NotificationRepository repository;
    private final NotificationPublisher publisher;

    public NotificationController(NotificationRepository repository, NotificationPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Поставить уведомление в очередь")
    public SendResponse send(@Valid @RequestBody SendRequest r) {
        var existing = repository.findByIdempotencyKeyAndChannel(r.idempotencyKey(), r.channel());
        if (existing.isPresent()) {
            Notification n = existing.get();
            if (!n.getRecipientId().equals(r.recipientId()) || !n.getTemplateCode().equals(r.templateCode())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "idempotencyKey уже занят другим запросом");
            }
            return new SendResponse(n.getId(), n.getStatus(), n.getUpdatedAt());
        }
        Notification n = repository.save(Notification.create(r.recipientId(), r.channel(), r.priority(),
                r.templateCode(), r.templateData(), r.idempotencyKey()));
        var response = new SendResponse(n.getId(), n.getStatus(), n.getUpdatedAt());
        publisher.publish(n);
        return response;
    }

    @GetMapping("/{trackingId}")
    @Operation(summary = "Статус одного уведомления")
    public NotificationView get(@PathVariable UUID trackingId) {
        return NotificationView.of(find(trackingId));
    }

    @GetMapping("/history/{userId}")
    @Operation(summary = "История отправок пользователя")
    public HistoryResponse history(@PathVariable String userId,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        var result = repository.findByRecipientIdOrderByCreatedAtDesc(userId,
                PageRequest.of(page, Math.min(size, 100)));
        return new HistoryResponse(result.map(NotificationView::of).getContent(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @PostMapping("/{trackingId}/replay")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Повторить отправку сообщения из DLQ")
    public NotificationView replay(@PathVariable UUID trackingId) {
        Notification n = find(trackingId);
        if (n.getStatus() != Status.FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Повторить можно только статус FAILED");
        }
        n.resetAttempts();
        n.changeStatus(Status.QUEUED, null);
        repository.save(n);
        var view = NotificationView.of(n);
        publisher.publish(n);
        return view;
    }

    private Notification find(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Уведомление не найдено"));
    }
}
