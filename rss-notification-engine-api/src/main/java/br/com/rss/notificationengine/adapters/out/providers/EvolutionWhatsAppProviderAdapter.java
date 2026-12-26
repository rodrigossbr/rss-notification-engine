package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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

        try {
            List<NotificationAttachment> attachments = notification.content().safeAttachments();
            if (attachments.isEmpty()) {
                Map<String, Object> payload = Map.of(
                        "number", cleanPhone,
                        "text", notification.content().body()
                );

                Map<String, Object> response = notificationRestClient.post()
                        .uri(baseUrl + "/message/sendText/" + instance)
                        .header("apikey", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(payload)
                        .retrieve()
                        .body(Map.class);

                return NotificationDispatchResult.builder()
                        .providerCode(config.getCode())
                        .providerType(ProviderType.EVOLUTION_API)
                        .providerMessageId(extractEvolutionId(response))
                        .rawResponse(response != null ? response.toString() : "OK")
                        .build();
            }

            List<String> messageIds = new ArrayList<>();
            for (int i = 0; i < attachments.size(); i++) {
                NotificationAttachment attachment = attachments.get(i);
                String mimeType = AttachmentMediaHelper.resolveContentType(attachment);
                String mediaType = AttachmentMediaHelper.classifyMediaType(mimeType);

                Map<String, Object> mediaPayload = new LinkedHashMap<>();
                mediaPayload.put("number", cleanPhone);
                mediaPayload.put("mediatype", mediaType);
                mediaPayload.put("mimetype", mimeType);
                mediaPayload.put("caption", i == 0 ? notification.content().body() : "");
                mediaPayload.put("media", attachment.contentBase64());
                mediaPayload.put("fileName", attachment.filename());

                Map<String, Object> response = notificationRestClient.post()
                        .uri(baseUrl + "/message/sendMedia/" + instance)
                        .header("apikey", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(mediaPayload)
                        .retrieve()
                        .body(Map.class);

                messageIds.add(extractEvolutionId(response));
            }

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.EVOLUTION_API)
                    .providerMessageId(messageIds.getFirst())
                    .rawResponse("Sent " + attachments.size() + " media attachment(s): " + messageIds)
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
