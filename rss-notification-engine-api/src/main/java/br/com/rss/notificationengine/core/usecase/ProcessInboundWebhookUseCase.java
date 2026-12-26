package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.adapters.out.webhooks.WebhookParserRegistry;
import br.com.rss.notificationengine.core.domain.InboundWebhookEvent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.WebhookEvent;
import br.com.rss.notificationengine.core.domain.WebhookProcessResult;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.ports.out.InboundWebhookParserStrategy;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInboundWebhookUseCase {

    private static final int MAX_WEBHOOK_HISTORY = 50;

    private final ManageProviderUseCase manageProviderUseCase;
    private final WebhookParserRegistry parserRegistry;
    private final NotificationLogRepositoryPort logRepositoryPort;

    public String verifyChallenge(String providerCode, Map<String, String> queryParams) {
        ProviderConfig config = manageProviderUseCase.findByCode(providerCode);
        InboundWebhookParserStrategy strategy = parserRegistry.getRequired(config.getType());
        return strategy.verifyChallenge(config, queryParams);
    }

    public WebhookProcessResult process(
            String providerCode,
            String requestUrl,
            Map<String, String> headers,
            Map<String, String> formParams,
            String rawBody
    ) {
        ProviderConfig config = manageProviderUseCase.findByCode(providerCode);
        InboundWebhookParserStrategy strategy = parserRegistry.getRequired(config.getType());

        List<InboundWebhookEvent> events = strategy.verifyAndParse(
                config,
                requestUrl,
                headers,
                formParams,
                rawBody
        );

        int updatedCount = 0;
        int ignoredCount = 0;

        for (InboundWebhookEvent inbound : events) {
            if (inbound.providerMessageId() == null || inbound.providerMessageId().isBlank()) {
                ignoredCount++;
                continue;
            }

            Optional<NotificationLog> found = logRepositoryPort.findByProviderMessageId(inbound.providerMessageId());
            if (found.isEmpty()) {
                log.debug("Webhook ignorado para provider={} messageId={} (log não encontrado)",
                        config.getCode(), inbound.providerMessageId());
                ignoredCount++;
                continue;
            }

            NotificationLog updated = applyEvent(found.get(), config.getCode(), inbound);
            logRepositoryPort.save(updated);
            updatedCount++;
            log.info("Webhook aplicado: provider={}, notificationId={}, messageId={}, event={}, status={}",
                    config.getCode(), updated.id(), inbound.providerMessageId(), inbound.rawEvent(), updated.status());
        }

        return WebhookProcessResult.builder()
                .providerCode(config.getCode())
                .eventsReceived(events.size())
                .logsUpdated(updatedCount)
                .eventsIgnored(ignoredCount)
                .build();
    }

    private NotificationLog applyEvent(
            NotificationLog existing,
            String providerCode,
            InboundWebhookEvent inbound
    ) {
        Instant now = Instant.now();
        Instant occurredAt = inbound.occurredAt() != null ? inbound.occurredAt() : now;

        List<WebhookEvent> history = new ArrayList<>(existing.safeWebhookEvents());
        history.add(WebhookEvent.builder()
                .providerCode(providerCode)
                .providerEvent(inbound.rawEvent())
                .mappedStatus(inbound.mappedStatus())
                .detail(inbound.detail())
                .occurredAt(occurredAt)
                .receivedAt(now)
                .build());
        if (history.size() > MAX_WEBHOOK_HISTORY) {
            history = new ArrayList<>(history.subList(history.size() - MAX_WEBHOOK_HISTORY, history.size()));
        }

        NotificationStatus nextStatus = resolveNextStatus(existing.status(), inbound.mappedStatus());
        Instant deliveredAt = existing.deliveredAt();
        Instant readAt = existing.readAt();
        String lastError = existing.lastError();

        if (inbound.mappedStatus() == NotificationStatus.DELIVERED && deliveredAt == null) {
            deliveredAt = occurredAt;
        }
        if (inbound.mappedStatus() == NotificationStatus.READ) {
            if (deliveredAt == null) {
                deliveredAt = occurredAt;
            }
            if (readAt == null) {
                readAt = occurredAt;
            }
        }
        if ((inbound.mappedStatus() == NotificationStatus.FAILED
                || inbound.mappedStatus() == NotificationStatus.BOUNCED)
                && inbound.detail() != null && !inbound.detail().isBlank()) {
            lastError = inbound.detail();
        }

        return existing.toBuilder()
                .status(nextStatus)
                .lastError(lastError)
                .webhookEvents(history)
                .deliveredAt(deliveredAt)
                .readAt(readAt)
                .updatedAt(now)
                .build();
    }

    private NotificationStatus resolveNextStatus(NotificationStatus current, NotificationStatus incoming) {
        if (incoming == null) {
            return current;
        }
        if (incoming == NotificationStatus.BOUNCED || incoming == NotificationStatus.FAILED) {
            return current == NotificationStatus.READ ? current : incoming;
        }
        return statusRank(incoming) >= statusRank(current) ? incoming : current;
    }

    private int statusRank(NotificationStatus status) {
        if (status == null) {
            return 0;
        }
        return switch (status) {
            case PENDING -> 1;
            case QUEUED -> 2;
            case PROCESSING -> 3;
            case RETRYING -> 4;
            case SENT -> 5;
            case DELIVERED -> 6;
            case READ -> 7;
            case FAILED, BOUNCED, DLQ -> 5;
        };
    }
}
