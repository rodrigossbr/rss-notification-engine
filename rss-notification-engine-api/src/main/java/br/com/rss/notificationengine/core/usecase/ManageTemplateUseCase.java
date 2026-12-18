package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplatePreviewResult;
import br.com.rss.notificationengine.core.domain.TemplateSearchFilter;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.DuplicateResourceException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.ports.out.TemplateEnginePort;
import br.com.rss.notificationengine.core.ports.out.TemplateRepositoryPort;
import br.com.rss.notificationengine.core.validation.TemplateValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ManageTemplateUseCase {

    private final TemplateRepositoryPort repositoryPort;
    private final TemplateEnginePort templateEnginePort;
    private final TemplateValidator validator;

    public Template create(Template incoming) {
        String normalizedKey = normalizeKey(incoming.getTemplateKey());
        if (repositoryPort.existsByTemplateKey(normalizedKey)) {
            throw new DuplicateResourceException("Já existe um template com a chave: " + normalizedKey);
        }

        Instant now = Instant.now();
        Template toSave = incoming.toBuilder()
                .id(UUID.randomUUID())
                .templateKey(normalizedKey)
                .variables(extractAllVariables(incoming.getSubjectTemplate(), incoming.getBodyTemplate()))
                .createdAt(now)
                .updatedAt(now)
                .build();

        validator.validate(toSave);
        return repositoryPort.save(toSave);
    }

    public Template update(String templateKey, Template incoming) {
        String normalizedKey = normalizeKey(templateKey);
        Template existing = findByKey(normalizedKey);

        Template updated = existing.toBuilder()
                .name(incoming.getName())
                .description(incoming.getDescription())
                .channel(incoming.getChannel())
                .subjectTemplate(incoming.getSubjectTemplate())
                .bodyTemplate(incoming.getBodyTemplate())
                .html(incoming.isHtml())
                .active(incoming.isActive())
                .variables(extractAllVariables(incoming.getSubjectTemplate(), incoming.getBodyTemplate()))
                .updatedAt(Instant.now())
                .build();

        validator.validate(updated);
        return repositoryPort.save(updated);
    }

    public Template findByKey(String templateKey) {
        String normalizedKey = normalizeKey(templateKey);
        return repositoryPort.findByTemplateKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("Template não encontrado: " + normalizedKey));
    }

    public Page<Template> search(TemplateSearchFilter filter, Pageable pageable) {
        return repositoryPort.search(filter, pageable);
    }

    public void delete(String templateKey) {
        String normalizedKey = normalizeKey(templateKey);
        if (!repositoryPort.existsByTemplateKey(normalizedKey)) {
            throw new ResourceNotFoundException("Template não encontrado: " + normalizedKey);
        }
        repositoryPort.deleteByTemplateKey(normalizedKey);
    }

    public TemplatePreviewResult previewByKey(String templateKey, Map<String, Object> params) {
        Template template = findByKey(templateKey);
        return previewInline(
                template.getSubjectTemplate(),
                template.getBodyTemplate(),
                template.isHtml(),
                params
        );
    }

    public TemplatePreviewResult previewInline(
            String subjectTemplate,
            String bodyTemplate,
            boolean html,
            Map<String, Object> params
    ) {
        if (bodyTemplate == null || bodyTemplate.isBlank()) {
            throw new BusinessException("O corpo do template (bodyTemplate) é obrigatório para pré-visualização.");
        }
        Map<String, Object> safeParams = params == null ? Map.of() : params;
        List<String> extracted = extractAllVariables(subjectTemplate, bodyTemplate);
        List<String> missing = extracted.stream()
                .filter(varName -> !safeParams.containsKey(varName))
                .toList();

        String renderedSubject = (subjectTemplate == null || subjectTemplate.isBlank())
                ? null
                : templateEnginePort.render(subjectTemplate, safeParams, false);
        String renderedBody = templateEnginePort.render(bodyTemplate, safeParams, html);

        return TemplatePreviewResult.builder()
                .renderedSubject(renderedSubject)
                .renderedBody(renderedBody)
                .extractedVariables(extracted)
                .missingVariables(missing)
                .build();
    }

    private List<String> extractAllVariables(String subjectTemplate, String bodyTemplate) {
        Set<String> vars = new LinkedHashSet<>();
        if (subjectTemplate != null && !subjectTemplate.isBlank()) {
            vars.addAll(templateEnginePort.extractVariables(subjectTemplate));
        }
        if (bodyTemplate != null && !bodyTemplate.isBlank()) {
            vars.addAll(templateEnginePort.extractVariables(bodyTemplate));
        }
        return List.copyOf(vars);
    }

    private String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            throw new BusinessException("A chave do template (templateKey) é obrigatória.");
        }
        return key.trim().toLowerCase();
    }
}
