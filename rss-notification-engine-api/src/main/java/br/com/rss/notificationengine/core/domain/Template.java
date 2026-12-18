package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class Template {

    private UUID id;
    private String templateKey;
    private String name;
    private String description;
    private NotificationChannel channel;
    private String subjectTemplate;
    private String bodyTemplate;
    private boolean html;
    private boolean active;
    private List<String> variables;
    private Instant createdAt;
    private Instant updatedAt;
}
