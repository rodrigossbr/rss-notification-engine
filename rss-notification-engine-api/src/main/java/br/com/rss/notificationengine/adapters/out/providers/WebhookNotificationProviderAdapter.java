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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WebhookNotificationProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.WEBHOOK;
    }

    @Override
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        String url = config.setting("url");
        String authHeader = config.setting("authHeader");
        String authValue = config.setting("authValue");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("notificationId", notification.id());
        payload.put("sendId", notification.sendId());
        payload.put("channel", notification.channel().name());
        payload.put("destination", notification.destination());
        payload.put("subject", notification.content().subject());
        payload.put("body", notification.content().body());
        payload.put("html", notification.content().html());
        payload.put("metadata", notification.content().safeMetadata());

        List<NotificationAttachment> attachments = notification.content().safeAttachments();
        if (!attachments.isEmpty()) {
            payload.put("attachments", attachments.stream()
                    .map(att -> Map.of(
                            "filename", att.filename(),
                            "contentType", AttachmentMediaHelper.resolveContentType(att),
                            "contentBase64", att.contentBase64()
                    ))
                    .toList());
        }

        try {
            RestClient.RequestBodySpec request = notificationRestClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON);

            if (authHeader != null && !authHeader.isBlank() && authValue != null && !authValue.isBlank()) {
                request = request.header(authHeader, authValue);
            }

            String response = request.body(payload).retrieve().body(String.class);

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.WEBHOOK)
                    .providerMessageId("webhook-" + UUID.randomUUID())
                    .rawResponse(response != null ? response : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Webhook HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com Webhook: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
