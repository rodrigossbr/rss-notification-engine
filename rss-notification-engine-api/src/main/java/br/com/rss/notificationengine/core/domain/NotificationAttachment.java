package br.com.rss.notificationengine.core.domain;

import lombok.Builder;

@Builder
public record NotificationAttachment(
        String filename,
        String contentType,
        String contentBase64
) {
}
