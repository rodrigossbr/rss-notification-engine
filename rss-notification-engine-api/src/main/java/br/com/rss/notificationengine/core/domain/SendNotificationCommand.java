package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import lombok.Builder;

import java.util.UUID;

@Builder
public record SendNotificationCommand(
        UUID sendId,
        String idempotencyKey,
        String destination,
        NotificationChannel channel,
        String providerCode,
        NotificationContent content,
        NotificationTemplateRef template,
        Integer maxAttempts
) {
}
