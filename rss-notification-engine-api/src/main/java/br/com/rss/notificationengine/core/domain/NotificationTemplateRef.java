package br.com.rss.notificationengine.core.domain;

import lombok.Builder;

import java.util.Map;

@Builder
public record NotificationTemplateRef(
        String templateKey,
        Map<String, Object> params
) {
    public Map<String, Object> safeParams() {
        return params == null ? Map.of() : params;
    }
}
