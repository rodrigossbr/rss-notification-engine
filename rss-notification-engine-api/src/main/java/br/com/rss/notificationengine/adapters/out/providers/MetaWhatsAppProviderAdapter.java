package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
        String endpointBase = baseUrl + "/" + apiVersion + "/" + phoneNumberId;

        try {
            List<NotificationAttachment> attachments = notification.content().safeAttachments();
            if (attachments.isEmpty()) {
                Map<String, Object> response = sendTextMessage(
                        endpointBase, accessToken, cleanPhone, notification.content().body()
                );
                return NotificationDispatchResult.builder()
                        .providerCode(config.getCode())
                        .providerType(ProviderType.META_WHATSAPP)
                        .providerMessageId(extractMetaMessageId(response))
                        .rawResponse(response != null ? response.toString() : "OK")
                        .build();
            }

            List<String> messageIds = new ArrayList<>();
            boolean bodyCaptionSent = false;
            String bodyText = notification.content().body();

            for (NotificationAttachment attachment : attachments) {
                String mimeType = AttachmentMediaHelper.resolveContentType(attachment);
                String mediaType = AttachmentMediaHelper.classifyMediaType(mimeType);

                if (!bodyCaptionSent && "audio".equals(mediaType) && bodyText != null && !bodyText.isBlank()) {
                    Map<String, Object> textResponse = sendTextMessage(endpointBase, accessToken, cleanPhone, bodyText);
                    messageIds.add(extractMetaMessageId(textResponse));
                    bodyCaptionSent = true;
                }

                String mediaId = uploadMedia(endpointBase, accessToken, attachment, mimeType);
                String caption = (!bodyCaptionSent && !"audio".equals(mediaType)) ? bodyText : null;
                if (caption != null) {
                    bodyCaptionSent = true;
                }

                Map<String, Object> mediaResponse = sendMediaMessage(
                        endpointBase, accessToken, cleanPhone, mediaType, mediaId, attachment.filename(), caption
                );
                messageIds.add(extractMetaMessageId(mediaResponse));
            }

            String primaryId = messageIds.isEmpty() ? "wamid-" + UUID.randomUUID() : messageIds.getFirst();
            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.META_WHATSAPP)
                    .providerMessageId(primaryId)
                    .rawResponse("Uploaded & sent " + attachments.size() + " media attachment(s): " + messageIds)
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Meta WhatsApp HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (ProviderDeliveryException ex) {
            throw ex;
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
    private Map<String, Object> sendTextMessage(
            String endpointBase,
            String accessToken,
            String cleanPhone,
            String bodyText
    ) {
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", cleanPhone,
                "type", "text",
                "text", Map.of(
                        "preview_url", false,
                        "body", bodyText
                )
        );
        return notificationRestClient.post()
                .uri(endpointBase + "/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(Map.class);
    }

    @SuppressWarnings("unchecked")
    private String uploadMedia(
            String endpointBase,
            String accessToken,
            NotificationAttachment attachment,
            String mimeType
    ) {
        byte[] bytes = AttachmentMediaHelper.decodeBytes(attachment);
        ByteArrayResource resource = new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return attachment.filename();
            }
        };

        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(mimeType));

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("messaging_product", "whatsapp");
        body.add("type", mimeType);
        body.add("file", new HttpEntity<>(resource, fileHeaders));

        Map<String, Object> uploadResponse = notificationRestClient.post()
                .uri(endpointBase + "/media")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(Map.class);

        if (uploadResponse == null || uploadResponse.get("id") == null) {
            throw new ProviderDeliveryException(
                    "meta-whatsapp",
                    "Meta WhatsApp não retornou media id ao fazer upload do arquivo '" + attachment.filename() + "'.",
                    false
            );
        }
        return String.valueOf(uploadResponse.get("id"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> sendMediaMessage(
            String endpointBase,
            String accessToken,
            String cleanPhone,
            String mediaType,
            String mediaId,
            String filename,
            String caption
    ) {
        Map<String, Object> mediaObject = new LinkedHashMap<>();
        mediaObject.put("id", mediaId);
        if ("document".equals(mediaType) && filename != null && !filename.isBlank()) {
            mediaObject.put("filename", filename);
        }
        if (caption != null && !caption.isBlank() && !"audio".equals(mediaType)) {
            mediaObject.put("caption", caption);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("messaging_product", "whatsapp");
        payload.put("recipient_type", "individual");
        payload.put("to", cleanPhone);
        payload.put("type", mediaType);
        payload.put(mediaType, mediaObject);

        return notificationRestClient.post()
                .uri(endpointBase + "/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(Map.class);
    }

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
