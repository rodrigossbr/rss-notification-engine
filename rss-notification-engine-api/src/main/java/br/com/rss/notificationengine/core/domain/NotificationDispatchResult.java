package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.Builder;

@Builder
public record NotificationDispatchResult(
        String providerCode,
        ProviderType providerType,
        String providerMessageId,
        String rawResponse
) {
}
