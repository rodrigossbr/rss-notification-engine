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

import java.util.ArrayList;
import java.util.List;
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
            List<NotificationAttachment> attachments = notification.content().safeAttachments();
            if (attachments.isEmpty()) {
                RestClient.RequestBodySpec request = applyCommonHeaders(
                        notificationRestClient.post()
                                .uri(baseUrl + "/" + topic)
                                .contentType(MediaType.TEXT_PLAIN),
                        title, priority, tags, token
                );

                Map<String, Object> response = request
                        .body(notification.content().body())
                        .retrieve()
                        .body(Map.class);

                return NotificationDispatchResult.builder()
                        .providerCode(config.getCode())
                        .providerType(ProviderType.NTFY)
                        .providerMessageId(extractNtfyId(response))
                        .rawResponse(response != null ? response.toString() : "OK")
                        .build();
            }

            List<String> messageIds = new ArrayList<>();
            for (int i = 0; i < attachments.size(); i++) {
                NotificationAttachment attachment = attachments.get(i);
                byte[] bytes = AttachmentMediaHelper.decodeBytes(attachment);
                String mimeType = AttachmentMediaHelper.resolveContentType(attachment);
                String messageHeader = i == 0
                        ? AttachmentMediaHelper.sanitizeHeaderValue(notification.content().body())
                        : "Anexo " + (i + 1) + ": " + AttachmentMediaHelper.sanitizeHeaderValue(attachment.filename());

                RestClient.RequestBodySpec request = applyCommonHeaders(
                        notificationRestClient.put()
                                .uri(baseUrl + "/" + topic)
                                .contentType(MediaType.parseMediaType(mimeType))
                                .header("Filename", AttachmentMediaHelper.sanitizeHeaderValue(attachment.filename()))
                                .header("Message", messageHeader),
                        title, priority, tags, token
                );

                Map<String, Object> response = request
                        .body(bytes)
                        .retrieve()
                        .body(Map.class);

                messageIds.add(extractNtfyId(response));
            }

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.NTFY)
                    .providerMessageId(messageIds.getFirst())
                    .rawResponse("Uploaded " + attachments.size() + " attachment(s) to ntfy: " + messageIds)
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

    private RestClient.RequestBodySpec applyCommonHeaders(
            RestClient.RequestBodySpec spec,
            String title,
            String priority,
            String tags,
            String token
    ) {
        RestClient.RequestBodySpec current = spec
                .header("Title", AttachmentMediaHelper.sanitizeHeaderValue(title))
                .header("Priority", AttachmentMediaHelper.sanitizeHeaderValue(priority));
        if (tags != null && !tags.isBlank()) {
            current = current.header("Tags", AttachmentMediaHelper.sanitizeHeaderValue(tags));
        }
        if (token != null && !token.isBlank()) {
            current = current.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return current;
    }

    private String extractNtfyId(Map<String, Object> response) {
        return response != null && response.get("id") != null
                ? String.valueOf(response.get("id"))
                : "ntfy-" + UUID.randomUUID();
    }
}
