package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Builder(toBuilder = true)
public record NotificationLog(
        UUID id,
        UUID sendId,
        String idempotencyKey,
        String destination,
        NotificationChannel channel,
        String requestedProvider,
        String usedProvider,
        NotificationContent content,
        NotificationStatus status,
        int attemptCount,
        int maxAttempts,
        String lastError,
        String providerMessageId,
        List<DeliveryAttempt> attempts,
        List<WebhookEvent> webhookEvents,
        Instant createdAt,
        Instant updatedAt,
        Instant sentAt,
        Instant deliveredAt,
        Instant readAt
) {
    public List<DeliveryAttempt> safeAttempts() {
        return attempts == null ? List.of() : attempts;
    }

    public List<WebhookEvent> safeWebhookEvents() {
        return webhookEvents == null ? List.of() : webhookEvents;
    }
}
