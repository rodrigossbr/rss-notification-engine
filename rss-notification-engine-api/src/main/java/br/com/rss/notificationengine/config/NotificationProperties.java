package br.com.rss.notificationengine.config;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "notification")
public class NotificationProperties {

    private RetryProperties retry = new RetryProperties();
    private CorsProperties cors = new CorsProperties();
    private SecurityProperties security = new SecurityProperties();
    private BrowserProperties browser = new BrowserProperties();
    private List<DefaultProviderProperties> providers = new ArrayList<>();

    public List<ProviderConfig> toDefaultProviderConfigs() {
        return providers.stream()
                .map(p -> ProviderConfig.builder()
                        .code(p.getCode() == null ? null : p.getCode().trim().toLowerCase())
                        .name(p.getName())
                        .channel(p.getChannel())
                        .type(p.getType())
                        .enabled(p.isEnabled())
                        .priority(p.getPriority())
                        .description(p.getDescription())
                        .settings(p.getSettings() == null ? Map.of() : new HashMap<>(p.getSettings()))
                        .source("PROPERTIES")
                        .build())
                .toList();
    }

    @Getter
    @Setter
    public static class RetryProperties {
        private int defaultMaxAttempts = 3;
        private long initialDelayMs = 5000L;
        private double multiplier = 3.0;
        private long maxDelayMs = 60000L;

        public long calculateDelayMs(int attemptNumber) {
            double computed = initialDelayMs * Math.pow(multiplier, Math.max(0, attemptNumber - 1));
            return Math.min((long) computed, maxDelayMs);
        }
    }

    @Getter
    @Setter
    public static class CorsProperties {
        private List<String> allowedOrigins = List.of("http://localhost:4200");
        private List<String> allowedMethods = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
        private List<String> allowedHeaders = List.of("*");
    }

    @Getter
    @Setter
    public static class SecurityProperties {
        private boolean apiKeyEnabled = false;
        private String apiKeyHeader = "X-API-Key";
        private String apiKey = "";
    }

    @Getter
    @Setter
    public static class BrowserProperties {
        private boolean openOnStartup = false;
    }

    @Getter
    @Setter
    public static class DefaultProviderProperties {
        private String code;
        private String name;
        private NotificationChannel channel;
        private ProviderType type;
        private boolean enabled = true;
        private int priority = 10;
        private String description;
        private Map<String, String> settings = new HashMap<>();
    }
}
