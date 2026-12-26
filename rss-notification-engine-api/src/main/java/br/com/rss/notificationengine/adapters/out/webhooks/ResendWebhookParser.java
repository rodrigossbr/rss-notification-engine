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
public class ResendWebhookParser implements InboundWebhookParserStrategy {

    @Override
    public ProviderType getType() {
        return ProviderType.RESEND;
    }

    @Override
    public List<InboundWebhookEvent> verifyAndParse(
            ProviderConfig config,
            String requestUrl,
            Map<String, String> headers,
            Map<String, String> formParams,
            String rawBody
    ) {
        String secret = config.setting("webhookSecret");
        if (secret != null && !secret.isBlank()) {
            String svixId = WebhookSignatureVerifier.headerIgnoreCase(headers, "svix-id");
            String svixTimestamp = WebhookSignatureVerifier.headerIgnoreCase(headers, "svix-timestamp");
            String svixSignature = WebhookSignatureVerifier.headerIgnoreCase(headers, "svix-signature");
            if (!WebhookSignatureVerifier.verifySvixSignature(
                    secret, svixId, svixTimestamp, rawBody, svixSignature)) {
                throw new WebhookAuthenticationException("Assinatura Svix (Resend) inválida.");
            }
        }

        JsonNode root = WebhookSignatureVerifier.readJson(rawBody);
        String eventType = root.path("type").asString(null);
        JsonNode data = root.path("data");
        String emailId = data.path("email_id").asString(null);
        if (emailId == null || emailId.isBlank()) {
            emailId = data.path("id").asString(null);
        }
        if (emailId == null || emailId.isBlank() || eventType == null || eventType.isBlank()) {
            return List.of();
        }

        String detail = null;
        if (!data.path("bounce").isMissingNode()) {
            detail = data.path("bounce").path("message").asString(null);
        } else if (!data.path("reason").isMissingNode()) {
            detail = data.path("reason").asString(null);
        }

        Instant occurredAt = parseInstant(root.path("created_at").asString(null));

        return List.of(InboundWebhookEvent.builder()
                .providerMessageId(emailId)
                .rawEvent(eventType)
                .mappedStatus(mapStatus(eventType))
                .detail(detail)
                .occurredAt(occurredAt)
                .build());
    }

    private NotificationStatus mapStatus(String eventType) {
        return switch (eventType.toLowerCase()) {
            case "email.sent" -> NotificationStatus.SENT;
            case "email.delivered" -> NotificationStatus.DELIVERED;
            case "email.opened", "email.clicked" -> NotificationStatus.READ;
            case "email.bounced" -> NotificationStatus.BOUNCED;
            case "email.complained", "email.failed" -> NotificationStatus.FAILED;
            case "email.delivery_delayed" -> NotificationStatus.RETRYING;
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
