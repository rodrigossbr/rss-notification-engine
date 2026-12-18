package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.Builder;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Builder
public record ProviderConfigResponse(
        UUID id,
        String code,
        String name,
        NotificationChannel channel,
        ProviderType type,
        boolean enabled,
        int priority,
        String description,
        String source,
        Map<String, String> settings,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProviderConfigResponse fromDomain(ProviderConfig config, Map<String, String> maskedSettings) {
        return ProviderConfigResponse.builder()
                .id(config.getId())
                .code(config.getCode())
                .name(config.getName())
                .channel(config.getChannel())
                .type(config.getType())
                .enabled(config.isEnabled())
                .priority(config.getPriority())
                .description(config.getDescription())
                .source(config.getSource())
                .settings(maskedSettings)
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }
}
