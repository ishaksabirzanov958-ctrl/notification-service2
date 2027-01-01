package com.portfolio.notification.api;

import com.portfolio.notification.api.Dto.*;
import com.portfolio.notification.domain.*;
import com.portfolio.notification.service.TemplateRenderer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.ZoneId;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Настройки и шаблоны")
public class SettingsController {
    private final UserPreferenceRepository preferences;
    private final TemplateRepository templates;

    public SettingsController(UserPreferenceRepository preferences, TemplateRepository templates) {
        this.preferences = preferences;
        this.templates = templates;
    }

    @PutMapping("/notifications/preferences/{userId}")
    @Operation(summary = "Каналы, контакты и тихие часы пользователя")
    public PreferencesRequest update(@PathVariable String userId, @Valid @RequestBody PreferencesRequest r) {
        QuietHoursDto q = r.quietHours();
        boolean enabled = q != null && q.enabled();
        LocalTime start = null;
        LocalTime end = null;
        String zone = null;
        if (enabled) {
            if (q.startTime() == null || q.endTime() == null || q.timezone() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите startTime, endTime и timezone");
            }
            try {
                start = LocalTime.parse(q.startTime());
                end = LocalTime.parse(q.endTime());
                zone = ZoneId.of(q.timezone()).getId();
            } catch (DateTimeException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Неверное время или часовой пояс");
            }
        }
        var c = r.contacts();
        preferences.save(new UserPreference(userId, c.email(), c.phone(), c.telegramChatId(), c.pushToken(),
                r.channels(), enabled, start, end, zone));
        return r;
    }

    @PostMapping("/templates")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать шаблон или его новую версию")
    public TemplateResponse create(@Valid @RequestBody TemplateRequest r) {
        int revision = templates.findFirstByCodeAndChannelOrderByRevisionDesc(r.code(), r.channel())
                .map(t -> t.getRevision() + 1)
                .orElse(1);
        var saved = templates.save(new MessageTemplate(r.code(), r.channel(), revision, r.subject(), r.body()));
        return new TemplateResponse(saved.getId(), saved.getRevision());
    }
}
