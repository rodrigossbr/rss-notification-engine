package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record NotificationAcceptedResponse(
        UUID id,
        UUID sendId,
        String idempotencyKey,
        NotificationChannel channel,
        String destination,
        NotificationStatus status,
        Instant createdAt
) {
    public static NotificationAcceptedResponse fromDomain(NotificationLog log) {
        return NotificationAcceptedResponse.builder()
                .id(log.id())
                .sendId(log.sendId())
                .idempotencyKey(log.idempotencyKey())
                .channel(log.channel())
                .destination(log.destination())
                .status(log.status())
                .createdAt(log.createdAt())
                .build();
    }
}
