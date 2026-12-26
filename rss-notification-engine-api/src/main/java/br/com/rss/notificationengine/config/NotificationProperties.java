package br.com.rss.notificationengine.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "notification")
public class NotificationProperties {

    private RetryProperties retry = new RetryProperties();
    private CorsProperties cors = new CorsProperties();
    private SecurityProperties security = new SecurityProperties();
    private BrowserProperties browser = new BrowserProperties();
    private ProviderSeedProperties providers = new ProviderSeedProperties();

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
        private String encryptionKey = "";
    }

    @Getter
    @Setter
    public static class BrowserProperties {
        private boolean openOnStartup = false;
    }

    @Getter
    @Setter
    public static class ProviderSeedProperties {
        private boolean seedDefaults = false;
        private boolean readOnly = false;
        private boolean ensureSmsMock = false;
        private String smtpHost = "localhost";
        private int smtpPort = 1025;
        private String smtpFrom = "no-reply@rss-notification.local";
        private String ntfyBaseUrl = "http://localhost:8090";
    }
}
