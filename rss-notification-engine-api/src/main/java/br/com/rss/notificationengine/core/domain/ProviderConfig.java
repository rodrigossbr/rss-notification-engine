package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class ProviderConfig {

    private UUID id;
    private String code;
    private String name;
    private NotificationChannel channel;
    private ProviderType type;
    private boolean enabled;
    private int priority;
    private Map<String, String> settings;
    private String description;
    private String source;
    private Instant createdAt;
    private Instant updatedAt;

    public String setting(String key) {
        return settings == null ? null : settings.get(key);
    }

    public String settingOrDefault(String key, String defaultValue) {
        String value = setting(key);
        return (value == null || value.isBlank()) ? defaultValue : value;
    }

    public boolean settingAsBoolean(String key, boolean defaultValue) {
        String value = setting(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }

    public int settingAsInt(String key, int defaultValue) {
        String value = setting(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }
}
