package br.com.rss.notificationengine.core.domain;

import lombok.Builder;

import java.util.List;
import java.util.Map;

@Builder(toBuilder = true)
public record NotificationContent(
        String subject,
        String body,
        boolean html,
        List<NotificationAttachment> attachments,
        Map<String, String> metadata
) {
    public List<NotificationAttachment> safeAttachments() {
        return attachments == null ? List.of() : attachments;
    }

    public Map<String, String> safeMetadata() {
        return metadata == null ? Map.of() : metadata;
    }
}
