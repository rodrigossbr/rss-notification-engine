package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ResendEmailProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.RESEND;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        String baseUrl = config.settingOrDefault("baseUrl", "https://api.resend.com");
        String apiKey = config.setting("apiKey");
        String from = config.setting("from");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("from", from);
        payload.put("to", List.of(notification.destination()));
        payload.put("subject", notification.content().subject() != null
                ? notification.content().subject()
                : "Notificação");
        if (notification.content().html()) {
            payload.put("html", notification.content().body());
        } else {
            payload.put("text", notification.content().body());
        }

        List<NotificationAttachment> attachments = notification.content().safeAttachments();
        if (!attachments.isEmpty()) {
            payload.put("attachments", attachments.stream()
                    .map(att -> {
                        Map<String, String> item = new LinkedHashMap<>();
                        item.put("filename", att.filename());
                        item.put("content", att.contentBase64());
                        String mime = AttachmentMediaHelper.resolveContentType(att);
                        item.put("content_type", mime);
                        return item;
                    })
                    .toList());
        }

        try {
            Map<String, Object> response = notificationRestClient.post()
                    .uri(baseUrl.replaceAll("/+$", "") + "/emails")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String id = response != null && response.get("id") != null
                    ? String.valueOf(response.get("id"))
                    : "resend-" + UUID.randomUUID();

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.RESEND)
                    .providerMessageId(id)
                    .rawResponse(response != null ? response.toString() : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Resend HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com Resend: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
