package br.com.rss.notificationengine.adapters.out.rabbitmq;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;

import java.util.UUID;

public record NotificationQueueMessage(
        UUID notificationId,
        UUID sendId,
        NotificationChannel channel,
        String correlationId,
        String dlqReason
) {
}
