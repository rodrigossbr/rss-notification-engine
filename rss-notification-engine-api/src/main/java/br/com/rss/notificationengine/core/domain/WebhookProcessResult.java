package br.com.rss.notificationengine.core.domain;

import lombok.Builder;

@Builder
public record WebhookProcessResult(
        String providerCode,
        int eventsReceived,
        int logsUpdated,
        int eventsIgnored
) {
}
