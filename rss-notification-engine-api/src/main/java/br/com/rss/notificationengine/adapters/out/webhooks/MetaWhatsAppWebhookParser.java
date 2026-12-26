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
public class MetaWhatsAppWebhookParser implements InboundWebhookParserStrategy {

    @Override
    public ProviderType getType() {
        return ProviderType.META_WHATSAPP;
    }

    @Override
    public String verifyChallenge(ProviderConfig config, Map<String, String> queryParams) {
        String mode = queryParams.get("hub.mode");
        String token = queryParams.get("hub.verify_token");
        String challenge = queryParams.get("hub.challenge");
        String expectedToken = config.setting("webhookVerifyToken");

        if (!"subscribe".equals(mode) || challenge == null || challenge.isBlank()) {
            throw new WebhookAuthenticationException("Parâmetros hub.mode ou hub.challenge inválidos.");
        }
        if (expectedToken == null || expectedToken.isBlank()
                || !WebhookSignatureVerifier.constantTimeEquals(expectedToken, token)) {
            throw new WebhookAuthenticationException("hub.verify_token inválido para o provedor " + config.getCode());
        }
        return challenge;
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
            String signature = WebhookSignatureVerifier.headerIgnoreCase(headers, "X-Hub-Signature-256");
            if (!WebhookSignatureVerifier.verifyHmacSha256Hex(secret, rawBody, signature, "sha256=")) {
                throw new WebhookAuthenticationException("Assinatura X-Hub-Signature-256 inválida.");
            }
        }

        JsonNode root = WebhookSignatureVerifier.readJson(rawBody);
        List<InboundWebhookEvent> events = new ArrayList<>();

        JsonNode entries = root.path("entry");
        if (!entries.isArray()) {
            return events;
        }

        for (JsonNode entry : entries) {
            JsonNode changes = entry.path("changes");
            if (!changes.isArray()) {
                continue;
            }
            for (JsonNode change : changes) {
                JsonNode statuses = change.path("value").path("statuses");
                if (!statuses.isArray()) {
                    continue;
                }
                for (JsonNode statusNode : statuses) {
                    String messageId = statusNode.path("id").asString(null);
                    String rawStatus = statusNode.path("status").asString(null);
                    if (messageId == null || messageId.isBlank() || rawStatus == null || rawStatus.isBlank()) {
                        continue;
                    }
                    events.add(InboundWebhookEvent.builder()
                            .providerMessageId(messageId)
                            .rawEvent(rawStatus)
                            .mappedStatus(mapStatus(rawStatus))
                            .detail(extractErrorDetail(statusNode))
                            .occurredAt(parseEpochSeconds(statusNode.path("timestamp").asString(null)))
                            .build());
                }
            }
        }
        return events;
    }

    private NotificationStatus mapStatus(String rawStatus) {
        return switch (rawStatus.toLowerCase()) {
            case "sent" -> NotificationStatus.SENT;
            case "delivered" -> NotificationStatus.DELIVERED;
            case "read" -> NotificationStatus.READ;
            case "failed" -> NotificationStatus.FAILED;
            default -> null;
        };
    }

    private String extractErrorDetail(JsonNode statusNode) {
        JsonNode errors = statusNode.path("errors");
        if (errors.isArray() && !errors.isEmpty()) {
            JsonNode first = errors.get(0);
            String code = first.path("code").asString("");
            String title = first.path("title").asString("");
            String msg = first.path("message").asString("");
            return ("[" + code + "] " + title + (msg.isBlank() ? "" : " - " + msg)).trim();
        }
        return null;
    }

    private Instant parseEpochSeconds(String value) {
        if (value == null || value.isBlank()) {
            return Instant.now();
        }
        try {
            return Instant.ofEpochSecond(Long.parseLong(value.trim()));
        } catch (NumberFormatException ex) {
            return Instant.now();
        }
    }
}
