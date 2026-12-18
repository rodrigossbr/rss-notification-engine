package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Builder
public record TemplateResponse(
        UUID id,
        String templateKey,
        String name,
        String description,
        NotificationChannel channel,
        String subjectTemplate,
        String bodyTemplate,
        boolean html,
        boolean active,
        List<String> variables,
        Instant createdAt,
        Instant updatedAt
) {
    public static TemplateResponse fromDomain(Template template) {
        return TemplateResponse.builder()
                .id(template.getId())
                .templateKey(template.getTemplateKey())
                .name(template.getName())
                .description(template.getDescription())
                .channel(template.getChannel())
                .subjectTemplate(template.getSubjectTemplate())
                .bodyTemplate(template.getBodyTemplate())
                .html(template.isHtml())
                .active(template.isActive())
                .variables(template.getVariables() == null ? List.of() : template.getVariables())
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .build();
    }
}
