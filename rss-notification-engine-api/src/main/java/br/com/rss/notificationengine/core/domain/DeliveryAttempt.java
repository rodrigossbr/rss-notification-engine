package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.Builder;

import java.time.Instant;

@Builder
public record DeliveryAttempt(
        int attemptNumber,
        String providerCode,
        ProviderType providerType,
        boolean success,
        String providerMessageId,
        String errorMessage,
        long durationMs,
        Instant attemptedAt
) {
}
