package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class EvolutionWhatsAppProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.EVOLUTION_API;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        String baseUrl = config.setting("baseUrl").replaceAll("/+$", "");
        String instance = config.setting("instance");
        String apiKey = config.setting("apiKey");
        String cleanPhone = notification.destination().replaceAll("[^0-9]", "");

        Map<String, Object> payload = Map.of(
                "number", cleanPhone,
                "text", notification.content().body()
        );

        try {
            Map<String, Object> response = notificationRestClient.post()
                    .uri(baseUrl + "/message/sendText/" + instance)
                    .header("apikey", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String id = extractEvolutionId(response);

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.EVOLUTION_API)
                    .providerMessageId(id)
                    .rawResponse(response != null ? response.toString() : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Evolution API HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com Evolution API: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }

    private String extractEvolutionId(Map<String, Object> response) {
        if (response != null && response.get("key") instanceof Map<?, ?> key && key.get("id") != null) {
            return String.valueOf(key.get("id"));
        }
        return "evo-" + UUID.randomUUID();
    }
}
