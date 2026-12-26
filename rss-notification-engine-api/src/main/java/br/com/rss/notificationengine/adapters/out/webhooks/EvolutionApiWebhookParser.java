package br.com.rss.notificationengine.adapters.out.webhooks;

import br.com.rss.notificationengine.core.domain.InboundWebhookEvent;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.WebhookAuthenticationException;
import br.com.rss.notificationengine.core.ports.out.InboundWebhookParserStrategy;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class EvolutionApiWebhookParser implements InboundWebhookParserStrategy {

    @Override
    public ProviderType getType() {
        return ProviderType.EVOLUTION_API;
    }

    @Override
    public List<InboundWebhookEvent> verifyAndParse(
            ProviderConfig config,
            String requestUrl,
            Map<String, String> headers,
            Map<String, String> formParams,
            String rawBody
    ) {
        String expectedSecret = config.setting("webhookSecret");
        if (expectedSecret != null && !expectedSecret.isBlank()) {
            String provided = WebhookSignatureVerifier.headerIgnoreCase(headers, "X-Webhook-Secret");
            if (provided == null || provided.isBlank()) {
                provided = WebhookSignatureVerifier.headerIgnoreCase(headers, "apikey");
            }
            if (!WebhookSignatureVerifier.constantTimeEquals(expectedSecret, provided)) {
                throw new WebhookAuthenticationException("Segredo de webhook da Evolution API inválido.");
            }
        }

        JsonNode root = WebhookSignatureVerifier.readJson(rawBody);
        String eventName = root.path("event").asString("messages.update");
        JsonNode data = root.path("data");
        if (data.isMissingNode() || data.isNull()) {
            return List.of();
        }

        String messageId = data.path("key").path("id").asString(null);
        if (messageId == null || messageId.isBlank()) {
            messageId = data.path("keyId").asString(null);
        }
        String rawStatus = data.path("status").asString(null);
        if (rawStatus == null || rawStatus.isBlank()) {
            rawStatus = data.path("update").path("status").asString(null);
        }

        if (messageId == null || messageId.isBlank() || rawStatus == null || rawStatus.isBlank()) {
            return List.of();
        }

        return List.of(InboundWebhookEvent.builder()
                .providerMessageId(messageId)
                .rawEvent(eventName + ":" + rawStatus)
                .mappedStatus(mapStatus(rawStatus))
                .detail(data.path("error").asString(null))
                .occurredAt(Instant.now())
                .build());
    }

    private NotificationStatus mapStatus(String rawStatus) {
        return switch (rawStatus.trim().toUpperCase()) {
            case "SERVER_ACK", "2", "SENT" -> NotificationStatus.SENT;
            case "DELIVERY_ACK", "3", "DELIVERED" -> NotificationStatus.DELIVERED;
            case "READ", "4", "PLAYED", "5" -> NotificationStatus.READ;
            case "ERROR", "0", "FAILED" -> NotificationStatus.FAILED;
            default -> null;
        };
    }
}
