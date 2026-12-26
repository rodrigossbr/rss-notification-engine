package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Builder;

import java.time.Instant;

@Builder
public record InboundWebhookEvent(
        String providerMessageId,
        String rawEvent,
        NotificationStatus mappedStatus,
        String detail,
        Instant occurredAt
) {
}
