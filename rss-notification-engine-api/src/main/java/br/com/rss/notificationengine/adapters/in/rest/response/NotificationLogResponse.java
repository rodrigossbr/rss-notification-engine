package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.DeliveryAttempt;
import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.WebhookEvent;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Builder
public record NotificationLogResponse(
        UUID id,
        UUID sendId,
        String idempotencyKey,
        String destination,
        NotificationChannel channel,
        String requestedProvider,
        String usedProvider,
        String subject,
        String body,
        boolean html,
        int attachmentsCount,
        List<AttachmentSummary> attachments,
        Map<String, String> metadata,
        NotificationStatus status,
        int attemptCount,
        int maxAttempts,
        String lastError,
        String providerMessageId,
        List<DeliveryAttempt> attempts,
        List<WebhookEvent> webhookEvents,
        Instant createdAt,
        Instant updatedAt,
        Instant sentAt,
        Instant deliveredAt,
        Instant readAt
) {
    public static NotificationLogResponse fromDomain(NotificationLog log) {
        List<NotificationAttachment> domainAttachments = log.content() != null
                ? log.content().safeAttachments()
                : List.of();
        List<AttachmentSummary> attachmentSummaries = domainAttachments.stream()
                .map(AttachmentSummary::fromDomain)
                .toList();

        return NotificationLogResponse.builder()
                .id(log.id())
                .sendId(log.sendId())
                .idempotencyKey(log.idempotencyKey())
                .destination(log.destination())
                .channel(log.channel())
                .requestedProvider(log.requestedProvider())
                .usedProvider(log.usedProvider())
                .subject(log.content() != null ? log.content().subject() : null)
                .body(log.content() != null ? log.content().body() : null)
                .html(log.content() != null && log.content().html())
                .attachmentsCount(attachmentSummaries.size())
                .attachments(attachmentSummaries)
                .metadata(log.content() != null ? log.content().safeMetadata() : Map.of())
                .status(log.status())
                .attemptCount(log.attemptCount())
                .maxAttempts(log.maxAttempts())
                .lastError(log.lastError())
                .providerMessageId(log.providerMessageId())
                .attempts(log.safeAttempts())
                .webhookEvents(log.safeWebhookEvents())
                .createdAt(log.createdAt())
                .updatedAt(log.updatedAt())
                .sentAt(log.sentAt())
                .deliveredAt(log.deliveredAt())
                .readAt(log.readAt())
                .build();
    }

    public record AttachmentSummary(
            String filename,
            String contentType,
            long sizeBytes
    ) {
        static AttachmentSummary fromDomain(NotificationAttachment attachment) {
            long size = 0;
            if (attachment.contentBase64() != null && !attachment.contentBase64().isBlank()) {
                try {
                    size = Base64.getDecoder().decode(attachment.contentBase64()).length;
                } catch (IllegalArgumentException ignored) {
                    size = 0;
                }
            }
            return new AttachmentSummary(
                    attachment.filename(),
                    attachment.contentType() != null ? attachment.contentType() : "application/octet-stream",
                    size
            );
        }
    }
}
