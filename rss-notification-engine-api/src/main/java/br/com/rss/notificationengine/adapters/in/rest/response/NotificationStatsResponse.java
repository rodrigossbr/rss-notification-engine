package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.NotificationStats;
import lombok.Builder;

import java.util.Map;

@Builder
public record NotificationStatsResponse(
        long total,
        Map<String, Long> byStatus,
        Map<String, Long> byChannel,
        Map<String, Long> byProvider,
        long sentLast24Hours,
        long failedLast24Hours
) {
    public static NotificationStatsResponse fromDomain(NotificationStats stats) {
        return NotificationStatsResponse.builder()
                .total(stats.total())
                .byStatus(stats.byStatus())
                .byChannel(stats.byChannel())
                .byProvider(stats.byProvider())
                .sentLast24Hours(stats.sentLast24Hours())
                .failedLast24Hours(stats.failedLast24Hours())
                .build();
    }
}
