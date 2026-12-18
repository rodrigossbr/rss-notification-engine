package br.com.rss.notificationengine.core.validation;

import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.ports.out.TemplateEnginePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class TemplateValidator implements Validator<Template> {

    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9-_]{1,79}$");

    private final TemplateEnginePort templateEnginePort;

    @Override
    public void validate(Template template) {
        if (template == null) {
            throw new BusinessException("Os dados do template são obrigatórios.");
        }
        if (template.getTemplateKey() == null
                || !KEY_PATTERN.matcher(template.getTemplateKey().trim().toLowerCase()).matches()) {
            throw new BusinessException(
                    "templateKey inválida. Use 2 a 80 caracteres alfanuméricos minúsculos, hífen ou underscore."
            );
        }
        if (template.getName() == null || template.getName().isBlank()) {
            throw new BusinessException("O nome do template é obrigatório.");
        }
        if (template.getChannel() == null) {
            throw new BusinessException("O canal do template é obrigatório.");
        }
        if (template.getBodyTemplate() == null || template.getBodyTemplate().isBlank()) {
            throw new BusinessException("O conteúdo (bodyTemplate) do template é obrigatório.");
        }

        templateEnginePort.validateSyntax(template.getBodyTemplate());
        if (template.getSubjectTemplate() != null && !template.getSubjectTemplate().isBlank()) {
            templateEnginePort.validateSyntax(template.getSubjectTemplate());
        }
    }
}
