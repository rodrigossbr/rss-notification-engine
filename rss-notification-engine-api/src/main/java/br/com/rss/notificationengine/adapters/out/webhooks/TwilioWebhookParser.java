package br.com.rss.notificationengine.adapters.out.webhooks;

import br.com.rss.notificationengine.core.domain.InboundWebhookEvent;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.WebhookAuthenticationException;
import br.com.rss.notificationengine.core.ports.out.InboundWebhookParserStrategy;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class TwilioWebhookParser implements InboundWebhookParserStrategy {

    @Override
    public ProviderType getType() {
        return ProviderType.TWILIO;
    }

    @Override
    public List<InboundWebhookEvent> verifyAndParse(
            ProviderConfig config,
            String requestUrl,
            Map<String, String> headers,
            Map<String, String> formParams,
            String rawBody
    ) {
        String authToken = config.setting("authToken");
        String signature = WebhookSignatureVerifier.headerIgnoreCase(headers, "X-Twilio-Signature");
        if (authToken != null && !authToken.isBlank()) {
            String validationUrl = config.setting("statusCallbackUrl");
            if (validationUrl == null || validationUrl.isBlank()) {
                validationUrl = requestUrl;
            }
            if (!WebhookSignatureVerifier.verifyTwilioSignature(authToken, validationUrl, formParams, signature)) {
                throw new WebhookAuthenticationException("Assinatura X-Twilio-Signature inválida.");
            }
        }

        if (formParams == null || formParams.isEmpty()) {
            return List.of();
        }

        String sid = formParams.get("MessageSid");
        if (sid == null || sid.isBlank()) {
            sid = formParams.get("SmsSid");
        }
        String rawStatus = formParams.get("MessageStatus");
        if (rawStatus == null || rawStatus.isBlank()) {
            rawStatus = formParams.get("SmsStatus");
        }

        if (sid == null || sid.isBlank() || rawStatus == null || rawStatus.isBlank()) {
            return List.of();
        }

        String errorCode = formParams.get("ErrorCode");
        String errorMessage = formParams.get("ErrorMessage");
        String detail = null;
        if (errorCode != null && !errorCode.isBlank()) {
            detail = "Twilio Error " + errorCode
                    + (errorMessage != null && !errorMessage.isBlank() ? ": " + errorMessage : "");
        }

        return List.of(InboundWebhookEvent.builder()
                .providerMessageId(sid)
                .rawEvent(rawStatus)
                .mappedStatus(mapStatus(rawStatus))
                .detail(detail)
                .occurredAt(Instant.now())
                .build());
    }

    private NotificationStatus mapStatus(String rawStatus) {
        return switch (rawStatus.toLowerCase()) {
            case "queued", "accepted" -> NotificationStatus.QUEUED;
            case "sending" -> NotificationStatus.PROCESSING;
            case "sent" -> NotificationStatus.SENT;
            case "delivered" -> NotificationStatus.DELIVERED;
            case "read" -> NotificationStatus.READ;
            case "undelivered", "failed", "canceled" -> NotificationStatus.FAILED;
            default -> null;
        };
    }
}
