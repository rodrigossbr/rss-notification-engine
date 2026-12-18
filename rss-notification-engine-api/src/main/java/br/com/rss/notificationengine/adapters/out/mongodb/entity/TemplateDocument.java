package br.com.rss.notificationengine.adapters.out.mongodb.entity;

import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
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
@Document(collection = "templates")
public class TemplateDocument {

    @Id
    private UUID id;

    @Indexed(unique = true)
    private String templateKey;

    private String name;
    private String description;

    @Indexed
    private NotificationChannel channel;

    private String subjectTemplate;
    private String bodyTemplate;
    private boolean html;
    private boolean active;
    private List<String> variables;
    private Instant createdAt;
    private Instant updatedAt;

    public static TemplateDocument fromDomain(Template template) {
        return TemplateDocument.builder()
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

    public Template toDomain() {
        return Template.builder()
                .id(id)
                .templateKey(templateKey)
                .name(name)
                .description(description)
                .channel(channel)
                .subjectTemplate(subjectTemplate)
                .bodyTemplate(bodyTemplate)
                .html(html)
                .active(active)
                .variables(variables == null ? List.of() : variables)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }
}
