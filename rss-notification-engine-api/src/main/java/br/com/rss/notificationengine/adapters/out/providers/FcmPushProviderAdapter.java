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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FcmPushProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.FCM;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        if (!notification.content().safeAttachments().isEmpty()) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Firebase Cloud Messaging (FCM) não suporta envio direto de arquivos anexos. "
                            + "Utilize o provedor ntfy ou informe uma URL pública nos metadados.",
                    false
            );
        }
        String baseUrl = config.settingOrDefault("baseUrl", "https://fcm.googleapis.com").replaceAll("/+$", "");
        String projectId = config.setting("projectId");
        String accessToken = config.setting("accessToken");

        Map<String, Object> fcmNotification = new LinkedHashMap<>();
        fcmNotification.put("title", notification.content().subject() != null
                ? notification.content().subject()
                : "Notificação");
        fcmNotification.put("body", notification.content().body());

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("token", notification.destination());
        message.put("notification", fcmNotification);
        if (!notification.content().safeMetadata().isEmpty()) {
            message.put("data", notification.content().safeMetadata());
        }

        Map<String, Object> payload = Map.of("message", message);

        try {
            Map<String, Object> response = notificationRestClient.post()
                    .uri(baseUrl + "/v1/projects/" + projectId + "/messages:send")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String id = response != null && response.get("name") != null
                    ? String.valueOf(response.get("name"))
                    : "fcm-" + UUID.randomUUID();

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.FCM)
                    .providerMessageId(id)
                    .rawResponse(response != null ? response.toString() : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "FCM HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com FCM: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
