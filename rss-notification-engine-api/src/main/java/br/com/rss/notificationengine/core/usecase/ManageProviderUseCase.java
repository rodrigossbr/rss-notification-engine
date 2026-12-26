package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.adapters.out.providers.ProviderStrategyRegistry;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.DuplicateResourceException;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.exception.ProviderReadOnlyException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import br.com.rss.notificationengine.core.validation.ProviderConfigValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ManageProviderUseCase {

    private static final String MASK_PREFIX = "****";

    private final ProviderConfigRepositoryPort repositoryPort;
    private final ProviderConfigValidator validator;
    private final ProviderStrategyRegistry strategyRegistry;
    private final NotificationProperties properties;

    public boolean isReadOnly() {
        return properties != null
                && properties.getProviders() != null
                && properties.getProviders().isReadOnly();
    }

    public List<ProviderConfig> listEffective(NotificationChannel channel) {
        List<ProviderConfig> stored = channel == null
                ? repositoryPort.findAll()
                : repositoryPort.findByChannel(channel);

        return stored.stream()
                .sorted(Comparator.comparingInt(ProviderConfig::getPriority)
                        .thenComparing(ProviderConfig::getCode))
                .toList();
    }

    public List<ProviderConfig> resolveActiveChain(NotificationChannel channel, String requestedProviderCode) {
        List<ProviderConfig> channelProviders = listEffective(channel);

        if (requestedProviderCode != null && !requestedProviderCode.isBlank()) {
            String normalized = requestedProviderCode.trim().toLowerCase();
            ProviderConfig requested = channelProviders.stream()
                    .filter(p -> p.getCode().equals(normalized))
                    .findFirst()
                    .orElseThrow(() -> new ProviderDeliveryException(
                            normalized,
                            "Provedor '" + normalized + "' não encontrado para o canal " + channel + ".",
                            false
                    ));
            if (!requested.isEnabled()) {
                throw new ProviderDeliveryException(
                        normalized,
                        "Provedor '" + normalized + "' está desabilitado.",
                        false
                );
            }
            return List.of(requested);
        }

        List<ProviderConfig> enabled = channelProviders.stream()
                .filter(ProviderConfig::isEnabled)
                .toList();

        if (enabled.isEmpty()) {
            throw new ProviderDeliveryException(
                    "none",
                    "Nenhum provedor habilitado para o canal " + channel + ".",
                    false
            );
        }
        return enabled;
    }

    public ProviderConfig findByCode(String code) {
        String normalized = normalizeCode(code);
        return repositoryPort.findByCode(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Provedor não encontrado: " + normalized));
    }

    public ProviderConfig create(ProviderConfig incoming) {
        assertWritable();
        String normalizedCode = normalizeCode(incoming.getCode());
        if (repositoryPort.existsByCode(normalizedCode)) {
            throw new DuplicateResourceException("Já existe um provedor cadastrado com o código: " + normalizedCode);
        }

        Instant now = Instant.now();
        ProviderConfig toSave = incoming.toBuilder()
                .id(UUID.randomUUID())
                .code(normalizedCode)
                .settings(copySettings(incoming.getSettings()))
                .createdAt(now)
                .updatedAt(now)
                .build();

        validator.validate(toSave);
        return repositoryPort.save(toSave);
    }

    public ProviderConfig update(String code, ProviderConfig incoming) {
        assertWritable();
        String normalizedCode = normalizeCode(code);
        ProviderConfig existing = findByCode(normalizedCode);

        Map<String, String> mergedSettings = mergeSettingsPreservingSecrets(
                existing,
                incoming.getSettings()
        );

        Instant now = Instant.now();
        ProviderConfig updated = ProviderConfig.builder()
                .id(existing.getId() != null ? existing.getId() : UUID.randomUUID())
                .code(normalizedCode)
                .name(incoming.getName())
                .channel(incoming.getChannel())
                .type(incoming.getType())
                .enabled(incoming.isEnabled())
                .priority(incoming.getPriority())
                .description(incoming.getDescription())
                .settings(mergedSettings)
                .createdAt(existing.getCreatedAt() != null ? existing.getCreatedAt() : now)
                .updatedAt(now)
                .build();

        validator.validate(updated);
        return repositoryPort.save(updated);
    }

    public ProviderConfig toggleEnabled(String code, boolean enabled) {
        assertWritable();
        String normalizedCode = normalizeCode(code);
        ProviderConfig existing = findByCode(normalizedCode);
        Instant now = Instant.now();

        ProviderConfig updated = existing.toBuilder()
                .id(existing.getId() != null ? existing.getId() : UUID.randomUUID())
                .enabled(enabled)
                .createdAt(existing.getCreatedAt() != null ? existing.getCreatedAt() : now)
                .updatedAt(now)
                .build();

        validator.validate(updated);
        return repositoryPort.save(updated);
    }

    public void delete(String code) {
        assertWritable();
        String normalizedCode = normalizeCode(code);
        if (!repositoryPort.existsByCode(normalizedCode)) {
            throw new ResourceNotFoundException("Provedor não encontrado: " + normalizedCode);
        }
        repositoryPort.deleteByCode(normalizedCode);
    }

    public NotificationDispatchResult testProvider(String code, String destination, String subject, String message) {
        ProviderConfig config = findByCode(code);
        if (!config.isEnabled()) {
            throw new BusinessException("Habilite o provedor '" + config.getCode() + "' antes de testá-lo.");
        }
        if (destination == null || destination.isBlank()) {
            throw new BusinessException("O destino do teste é obrigatório.");
        }

        String testSubject = (subject == null || subject.isBlank())
                ? "RSS Notification Engine - Teste de Provedor (" + config.getCode() + ")"
                : subject;
        String testBody = (message == null || message.isBlank())
                ? "Mensagem de teste enviada pelo provedor '" + config.getName() + "' (" + config.getType() + ")."
                : message;

        NotificationLog probe = NotificationLog.builder()
                .id(UUID.randomUUID())
                .sendId(UUID.randomUUID())
                .destination(destination.trim())
                .channel(config.getChannel())
                .requestedProvider(config.getCode())
                .status(NotificationStatus.PROCESSING)
                .content(NotificationContent.builder()
                        .subject(testSubject)
                        .body(testBody)
                        .html(false)
                        .build())
                .createdAt(Instant.now())
                .build();

        return strategyRegistry.getStrategy(config.getType()).send(probe, config);
    }

    public Map<String, String> maskSecrets(ProviderConfig config) {
        if (isReadOnly()) {
            return Map.of();
        }
        if (config.getSettings() == null || config.getSettings().isEmpty()) {
            return Map.of();
        }
        Map<String, String> masked = new LinkedHashMap<>();
        List<String> secretKeys = config.getType() != null ? config.getType().getSecretSettings() : List.of();
        config.getSettings().forEach((key, value) -> {
            if (secretKeys.contains(key) && value != null && !value.isBlank()) {
                String suffix = value.length() > 4 ? value.substring(value.length() - 4) : "";
                masked.put(key, MASK_PREFIX + suffix);
            } else {
                masked.put(key, value);
            }
        });
        return masked;
    }

    private void assertWritable() {
        if (isReadOnly()) {
            throw new ProviderReadOnlyException(
                    "Alteração de provedores desabilitada neste ambiente (modo somente leitura)."
            );
        }
    }

    private Map<String, String> mergeSettingsPreservingSecrets(
            ProviderConfig existing,
            Map<String, String> incomingSettings
    ) {
        Map<String, String> result = copySettings(incomingSettings);
        List<String> secretKeys = existing.getType() != null ? existing.getType().getSecretSettings() : List.of();
        for (String secretKey : secretKeys) {
            String incomingVal = result.get(secretKey);
            String existingVal = existing.setting(secretKey);
            if ((incomingVal == null || incomingVal.isBlank() || incomingVal.startsWith(MASK_PREFIX))
                    && existingVal != null && !existingVal.isBlank()) {
                result.put(secretKey, existingVal);
            }
        }
        return result;
    }

    private Map<String, String> copySettings(Map<String, String> settings) {
        return settings == null ? new HashMap<>() : new HashMap<>(settings);
    }

    private String normalizeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException("O código do provedor é obrigatório.");
        }
        return code.trim().toLowerCase();
    }
}
