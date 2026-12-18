package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NtfyPushProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.NTFY;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        String baseUrl = config.settingOrDefault("baseUrl", "https://ntfy.sh").replaceAll("/+$", "");
        String topic = notification.destination().replaceAll("^/+", "");
        String token = config.setting("accessToken");
        String defaultPriority = config.settingOrDefault("defaultPriority", "default");

        Map<String, String> metadata = notification.content().safeMetadata();
        String title = notification.content().subject() != null
                ? notification.content().subject()
                : "RSS Notification";
        String priority = metadata.getOrDefault("priority", defaultPriority);
        String tags = metadata.get("tags");

        try {
            RestClient.RequestBodySpec request = notificationRestClient.post()
                    .uri(baseUrl + "/" + topic)
                    .contentType(MediaType.TEXT_PLAIN)
                    .header("Title", title)
                    .header("Priority", priority);

            if (tags != null && !tags.isBlank()) {
                request = request.header("Tags", tags);
            }
            if (token != null && !token.isBlank()) {
                request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }

            Map<String, Object> response = request
                    .body(notification.content().body())
                    .retrieve()
                    .body(Map.class);

            String id = response != null && response.get("id") != null
                    ? String.valueOf(response.get("id"))
                    : "ntfy-" + UUID.randomUUID();

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.NTFY)
                    .providerMessageId(id)
                    .rawResponse(response != null ? response.toString() : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "ntfy HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com ntfy: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
