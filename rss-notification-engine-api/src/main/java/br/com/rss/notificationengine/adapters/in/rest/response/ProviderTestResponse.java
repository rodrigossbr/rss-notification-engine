package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.Builder;

@Builder
public record ProviderTestResponse(
        String providerCode,
        ProviderType providerType,
        String providerMessageId,
        String rawResponse
) {
    public static ProviderTestResponse fromDomain(NotificationDispatchResult result) {
        return ProviderTestResponse.builder()
                .providerCode(result.providerCode())
                .providerType(result.providerType())
                .providerMessageId(result.providerMessageId())
                .rawResponse(result.rawResponse())
                .build();
    }
}
