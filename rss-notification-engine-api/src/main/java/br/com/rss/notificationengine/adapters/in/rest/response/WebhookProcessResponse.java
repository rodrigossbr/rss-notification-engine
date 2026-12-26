package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.WebhookProcessResult;
import lombok.Builder;

@Builder
public record WebhookProcessResponse(
        String providerCode,
        int eventsReceived,
        int logsUpdated,
        int eventsIgnored
) {
    public static WebhookProcessResponse fromDomain(WebhookProcessResult result) {
        return WebhookProcessResponse.builder()
                .providerCode(result.providerCode())
                .eventsReceived(result.eventsReceived())
                .logsUpdated(result.logsUpdated())
                .eventsIgnored(result.eventsIgnored())
                .build();
    }
}
