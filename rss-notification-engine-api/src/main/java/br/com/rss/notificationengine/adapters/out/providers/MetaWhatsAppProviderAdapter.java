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

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class MetaWhatsAppProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.META_WHATSAPP;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        String baseUrl = config.settingOrDefault("baseUrl", "https://graph.facebook.com").replaceAll("/+$", "");
        String apiVersion = config.settingOrDefault("apiVersion", "v22.0");
        String phoneNumberId = config.setting("phoneNumberId");
        String accessToken = config.setting("accessToken");
        String cleanPhone = notification.destination().replaceAll("[^0-9]", "");

        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", cleanPhone,
                "type", "text",
                "text", Map.of(
                        "preview_url", false,
                        "body", notification.content().body()
                )
        );

        try {
            Map<String, Object> response = notificationRestClient.post()
                    .uri(baseUrl + "/" + apiVersion + "/" + phoneNumberId + "/messages")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String id = extractMetaMessageId(response);

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.META_WHATSAPP)
                    .providerMessageId(id)
                    .rawResponse(response != null ? response.toString() : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Meta WhatsApp HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com Meta WhatsApp: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }

    @SuppressWarnings("unchecked")
    private String extractMetaMessageId(Map<String, Object> response) {
        if (response != null && response.get("messages") instanceof List<?> messages && !messages.isEmpty()) {
            Object first = messages.getFirst();
            if (first instanceof Map<?, ?> map && map.get("id") != null) {
                return String.valueOf(map.get("id"));
            }
        }
        return "wamid-" + UUID.randomUUID();
    }
}
