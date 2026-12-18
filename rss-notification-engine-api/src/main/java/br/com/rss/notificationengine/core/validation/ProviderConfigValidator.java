package br.com.rss.notificationengine.core.validation;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class ProviderConfigValidator implements Validator<ProviderConfig> {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9-_]{1,59}$");

    @Override
    public void validate(ProviderConfig config) {
        if (config == null) {
            throw new BusinessException("Os dados do provedor são obrigatórios.");
        }
        if (config.getCode() == null || !CODE_PATTERN.matcher(config.getCode().trim().toLowerCase()).matches()) {
            throw new BusinessException(
                    "Código do provedor inválido. Use 2 a 60 caracteres alfanuméricos minúsculos, hífen ou underscore."
            );
        }
        if (config.getName() == null || config.getName().isBlank()) {
            throw new BusinessException("O nome do provedor é obrigatório.");
        }
        if (config.getChannel() == null) {
            throw new BusinessException("O canal do provedor é obrigatório.");
        }
        if (config.getType() == null) {
            throw new BusinessException("O tipo do provedor é obrigatório.");
        }
        if (!config.getType().supports(config.getChannel())) {
            throw new BusinessException(
                    "O provedor " + config.getType() + " não suporta o canal " + config.getChannel() + "."
            );
        }
        if (config.getPriority() < 0) {
            throw new BusinessException("A prioridade do provedor deve ser maior ou igual a zero.");
        }
        if (config.isEnabled()) {
            validateRequiredSettings(config);
        }
    }

    private void validateRequiredSettings(ProviderConfig config) {
        List<String> missing = new ArrayList<>();
        for (String requiredKey : config.getType().getRequiredSettings()) {
            String value = config.setting(requiredKey);
            if (value == null || value.isBlank()) {
                missing.add(requiredKey);
            }
        }
        if (!missing.isEmpty()) {
            throw new BusinessException(
                    "Configurações obrigatórias ausentes para o provedor "
                            + config.getType() + ": " + String.join(", ", missing)
            );
        }
    }
}
