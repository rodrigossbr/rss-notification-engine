package br.com.rss.notificationengine.adapters.out.mongodb.entity;

import br.com.rss.notificationengine.core.domain.DeliveryAttempt;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.WebhookEvent;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "notification_logs")
@CompoundIndex(name = "idx_channel_status_created", def = "{'channel': 1, 'status': 1, 'createdAt': -1}")
public class NotificationLogDocument {

    @Id
    private UUID id;

    @Indexed
    private UUID sendId;

    @Indexed(unique = true, sparse = true)
    private String idempotencyKey;

    @Indexed
    private String destination;

    @Indexed
    private NotificationChannel channel;

    private String requestedProvider;

    @Indexed
    private String usedProvider;

    private NotificationContent content;

    @Indexed
    private NotificationStatus status;

    private int attemptCount;
    private int maxAttempts;
    private String lastError;

    @Indexed(sparse = true)
    private String providerMessageId;

    private List<DeliveryAttempt> attempts;
    private List<WebhookEvent> webhookEvents;

    @Indexed
    private Instant createdAt;
    private Instant updatedAt;
    private Instant sentAt;
    private Instant deliveredAt;
    private Instant readAt;

    public static NotificationLogDocument fromDomain(NotificationLog log) {
        return NotificationLogDocument.builder()
                .id(log.id())
                .sendId(log.sendId())
                .idempotencyKey(log.idempotencyKey())
                .destination(log.destination())
                .channel(log.channel())
                .requestedProvider(log.requestedProvider())
                .usedProvider(log.usedProvider())
                .content(log.content())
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

    public NotificationLog toDomain() {
        return NotificationLog.builder()
                .id(id)
                .sendId(sendId)
                .idempotencyKey(idempotencyKey)
                .destination(destination)
                .channel(channel)
                .requestedProvider(requestedProvider)
                .usedProvider(usedProvider)
                .content(content)
                .status(status)
                .attemptCount(attemptCount)
                .maxAttempts(maxAttempts)
                .lastError(lastError)
                .providerMessageId(providerMessageId)
                .attempts(attempts == null ? List.of() : attempts)
                .webhookEvents(webhookEvents == null ? List.of() : webhookEvents)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .sentAt(sentAt)
                .deliveredAt(deliveredAt)
                .readAt(readAt)
                .build();
    }
}
