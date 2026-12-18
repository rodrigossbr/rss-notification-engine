package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record NotificationSearchFilter(
        UUID sendId,
        String destination,
        NotificationChannel channel,
        NotificationStatus status,
        String providerCode,
        Instant from,
        Instant to
) {
}
