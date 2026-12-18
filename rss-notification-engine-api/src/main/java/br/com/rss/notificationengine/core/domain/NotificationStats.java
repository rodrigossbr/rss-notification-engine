package br.com.rss.notificationengine.core.domain;

import lombok.Builder;

import java.util.Map;

@Builder
public record NotificationStats(
        long total,
        Map<String, Long> byStatus,
        Map<String, Long> byChannel,
        Map<String, Long> byProvider,
        long sentLast24Hours,
        long failedLast24Hours
) {
}
