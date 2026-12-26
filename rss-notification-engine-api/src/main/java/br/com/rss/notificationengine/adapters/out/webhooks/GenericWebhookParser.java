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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class GenericWebhookParser implements InboundWebhookParserStrategy {

    @Override
    public ProviderType getType() {
        return ProviderType.WEBHOOK;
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
            String signature = WebhookSignatureVerifier.headerIgnoreCase(headers, "X-Webhook-Signature");
            String directSecret = WebhookSignatureVerifier.headerIgnoreCase(headers, "X-Webhook-Secret");
            boolean validSignature = signature != null
                    && WebhookSignatureVerifier.verifyHmacSha256Hex(expectedSecret, rawBody, signature, "sha256=");
            boolean validDirect = directSecret != null
                    && WebhookSignatureVerifier.constantTimeEquals(expectedSecret, directSecret);
            if (!validSignature && !validDirect) {
                throw new WebhookAuthenticationException(
                        "Header X-Webhook-Secret ou assinatura X-Webhook-Signature inválida.");
            }
        }

        JsonNode root = WebhookSignatureVerifier.readJson(rawBody);
        List<InboundWebhookEvent> events = new ArrayList<>();

        if (root.has("events") && root.path("events").isArray()) {
            for (JsonNode item : root.path("events")) {
                parseSingle(item, events);
            }
        } else {
            parseSingle(root, events);
        }
        return events;
    }

    private void parseSingle(JsonNode node, List<InboundWebhookEvent> target) {
        String messageId = node.path("providerMessageId").asString(null);
        String rawStatus = node.path("status").asString(null);
        String rawEvent = node.path("event").asString(rawStatus);
        if (messageId == null || messageId.isBlank() || rawStatus == null || rawStatus.isBlank()) {
            return;
        }
        target.add(InboundWebhookEvent.builder()
                .providerMessageId(messageId)
                .rawEvent(rawEvent)
                .mappedStatus(mapStatus(rawStatus))
                .detail(node.path("detail").asString(null))
                .occurredAt(parseInstant(node.path("occurredAt").asString(null)))
                .build());
    }

    private NotificationStatus mapStatus(String rawStatus) {
        return switch (rawStatus.trim().toUpperCase()) {
            case "SENT" -> NotificationStatus.SENT;
            case "DELIVERED" -> NotificationStatus.DELIVERED;
            case "READ", "OPENED" -> NotificationStatus.READ;
            case "BOUNCED", "BOUNCE" -> NotificationStatus.BOUNCED;
            case "FAILED", "UNDELIVERED", "ERROR" -> NotificationStatus.FAILED;
            case "RETRYING" -> NotificationStatus.RETRYING;
            default -> null;
        };
    }

    private Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return Instant.now();
        }
        try {
            return Instant.parse(value.trim());
        } catch (Exception ex) {
            return Instant.now();
        }
    }
}
