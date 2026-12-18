package br.com.rss.notificationengine.adapters.out.mongodb.entity;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "provider_configs")
public class ProviderConfigDocument {

    @Id
    private UUID id;

    @Indexed(unique = true)
    private String code;

    private String name;

    @Indexed
    private NotificationChannel channel;

    private ProviderType type;
    private boolean enabled;
    private int priority;
    private Map<String, String> settings;
    private String description;
    private Instant createdAt;
    private Instant updatedAt;

    public static ProviderConfigDocument fromDomain(ProviderConfig config) {
        return ProviderConfigDocument.builder()
                .id(config.getId())
                .code(config.getCode())
                .name(config.getName())
                .channel(config.getChannel())
                .type(config.getType())
                .enabled(config.isEnabled())
                .priority(config.getPriority())
                .settings(config.getSettings())
                .description(config.getDescription())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    public ProviderConfig toDomain() {
        return ProviderConfig.builder()
                .id(id)
                .code(code)
                .name(name)
                .channel(channel)
                .type(type)
                .enabled(enabled)
                .priority(priority)
                .settings(settings == null ? Map.of() : settings)
                .description(description)
                .source("DATABASE")
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }
}
