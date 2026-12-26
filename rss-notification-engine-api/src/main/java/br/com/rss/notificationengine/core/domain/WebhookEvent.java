package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Builder;

import java.time.Instant;

@Builder
public record WebhookEvent(
        String providerCode,
        String providerEvent,
        NotificationStatus mappedStatus,
        String detail,
        Instant occurredAt,
        Instant receivedAt
) {
}
