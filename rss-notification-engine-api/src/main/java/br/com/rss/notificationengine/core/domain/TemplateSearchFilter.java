package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import lombok.Builder;

@Builder
public record TemplateSearchFilter(
        String search,
        NotificationChannel channel,
        Boolean active
) {
}
