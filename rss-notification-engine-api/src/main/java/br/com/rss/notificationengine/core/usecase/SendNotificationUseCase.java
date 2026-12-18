package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.SendNotificationCommand;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.TemplateEnginePort;
import br.com.rss.notificationengine.core.ports.out.TemplateRepositoryPort;
import br.com.rss.notificationengine.core.validation.SendNotificationValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SendNotificationUseCase {

    private final NotificationLogRepositoryPort logRepositoryPort;
    private final TemplateRepositoryPort templateRepositoryPort;
    private final TemplateEnginePort templateEnginePort;
    private final NotificationBrokerPort brokerPort;
    private final SendNotificationValidator validator;
    private final NotificationProperties properties;

    public NotificationLog execute(SendNotificationCommand command) {
        validator.validate(command);

        String idempotencyKey = normalizeBlank(command.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<NotificationLog> existing = logRepositoryPort.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Requisição idempotente detectada para idempotencyKey={}. Retornando log existente id={}",
                        idempotencyKey, existing.get().id());
                return existing.get();
            }
        }

        NotificationContent resolvedContent = resolveContent(command);
        Instant now = Instant.now();
        int maxAttempts = command.maxAttempts() != null
                ? command.maxAttempts()
                : properties.getRetry().getDefaultMaxAttempts();

        NotificationLog initialLog = NotificationLog.builder()
                .id(UUID.randomUUID())
                .sendId(command.sendId() != null ? command.sendId() : UUID.randomUUID())
                .idempotencyKey(idempotencyKey)
                .destination(command.destination().trim())
                .channel(command.channel())
                .requestedProvider(normalizeLower(command.providerCode()))
                .content(resolvedContent)
                .template(command.template())
                .status(NotificationStatus.PENDING)
                .attemptCount(0)
                .maxAttempts(maxAttempts)
                .attempts(List.of())
                .createdAt(now)
                .updatedAt(now)
                .build();

        NotificationLog persisted = logRepositoryPort.save(initialLog);

        try {
            brokerPort.publish(persisted);
            NotificationLog queued = persisted.toBuilder()
                    .status(NotificationStatus.QUEUED)
                    .updatedAt(Instant.now())
                    .build();
            log.info("Notificação enfileirada com sucesso. id={}, sendId={}, channel={}",
                    queued.id(), queued.sendId(), queued.channel());
            return logRepositoryPort.save(queued);
        } catch (Exception ex) {
            log.error("Falha ao publicar notificação id={} no broker: {}", persisted.id(), ex.getMessage());
            NotificationLog failed = persisted.toBuilder()
                    .status(NotificationStatus.FAILED)
                    .lastError("Falha ao publicar na fila RabbitMQ: " + ex.getMessage())
                    .updatedAt(Instant.now())
                    .build();
            logRepositoryPort.save(failed);
            throw new BusinessException("Não foi possível enfileirar a notificação: " + ex.getMessage(), ex);
        }
    }

    public List<NotificationLog> executeBatch(List<SendNotificationCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            throw new BusinessException("A lista de notificações em lote não pode ser vazia.");
        }
        if (commands.size() > 100) {
            throw new BusinessException("O envio em lote aceita no máximo 100 notificações por requisição.");
        }
        return commands.stream()
                .map(this::execute)
                .toList();
    }

    private NotificationContent resolveContent(SendNotificationCommand command) {
        NotificationContent baseContent = command.content() != null
                ? command.content()
                : NotificationContent.builder().build();

        if (command.template() == null
                || command.template().templateKey() == null
                || command.template().templateKey().isBlank()) {
            return baseContent;
        }

        String templateKey = command.template().templateKey().trim().toLowerCase();
        Template template = templateRepositoryPort.findByTemplateKey(templateKey)
                .orElseThrow(() -> new ResourceNotFoundException("Template não encontrado: " + templateKey));

        if (!template.isActive()) {
            throw new BusinessException("O template '" + templateKey + "' está inativo.");
        }
        if (template.getChannel() != command.channel()) {
            throw new BusinessException(
                    "O template '" + templateKey + "' pertence ao canal "
                            + template.getChannel() + " e não ao canal " + command.channel() + "."
            );
        }

        Map<String, Object> params = command.template().safeParams();
        String renderedBody = templateEnginePort.render(template.getBodyTemplate(), params, template.isHtml());
        String renderedSubject = baseContent.subject();
        if ((renderedSubject == null || renderedSubject.isBlank())
                && template.getSubjectTemplate() != null
                && !template.getSubjectTemplate().isBlank()) {
            renderedSubject = templateEnginePort.render(template.getSubjectTemplate(), params, false);
        }

        return baseContent.toBuilder()
                .subject(renderedSubject)
                .body(renderedBody)
                .html(template.isHtml())
                .build();
    }

    private String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private String normalizeLower(String value) {
        return (value == null || value.isBlank()) ? null : value.trim().toLowerCase();
    }
}
