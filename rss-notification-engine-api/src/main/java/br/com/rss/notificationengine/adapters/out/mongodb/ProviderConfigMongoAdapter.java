package br.com.rss.notificationengine.adapters.out.mongodb;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.ProviderConfigDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.ProviderConfigMongoRepository;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.SecretCryptoPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ProviderConfigMongoAdapter implements ProviderConfigRepositoryPort {

    private final ProviderConfigMongoRepository repository;
    private final SecretCryptoPort secretCryptoPort;

    @Override
    public ProviderConfig save(ProviderConfig providerConfig) {
        ProviderConfig encrypted = encryptSecrets(providerConfig);
        ProviderConfigDocument saved = repository.save(ProviderConfigDocument.fromDomain(encrypted));
        return decryptSecrets(saved.toDomain());
    }

    @Override
    public Optional<ProviderConfig> findByCode(String code) {
        return repository.findByCode(code)
                .map(ProviderConfigDocument::toDomain)
                .map(this::decryptSecrets);
    }

    @Override
    public boolean existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public List<ProviderConfig> findAll() {
        return repository.findAll().stream()
                .map(ProviderConfigDocument::toDomain)
                .map(this::decryptSecrets)
                .toList();
    }

    @Override
    public List<ProviderConfig> findByChannel(NotificationChannel channel) {
        return repository.findByChannel(channel).stream()
                .map(ProviderConfigDocument::toDomain)
                .map(this::decryptSecrets)
                .toList();
    }

    @Override
    public long count() {
        return repository.count();
    }

    @Override
    public void deleteByCode(String code) {
        repository.deleteByCode(code);
    }

    private ProviderConfig encryptSecrets(ProviderConfig config) {
        return transformSecretSettings(config, true);
    }

    private ProviderConfig decryptSecrets(ProviderConfig config) {
        return transformSecretSettings(config, false);
    }

    private ProviderConfig transformSecretSettings(ProviderConfig config, boolean encrypt) {
        if (config == null || config.getSettings() == null || config.getSettings().isEmpty()
                || config.getType() == null || config.getType().getSecretSettings().isEmpty()) {
            return config;
        }
        List<String> secretKeys = config.getType().getSecretSettings();
        Map<String, String> transformed = new LinkedHashMap<>();
        config.getSettings().forEach((key, value) -> {
            if (secretKeys.contains(key) && value != null && !value.isBlank()) {
                transformed.put(key, encrypt ? secretCryptoPort.encrypt(value) : secretCryptoPort.decrypt(value));
            } else {
                transformed.put(key, value);
            }
        });
        return config.toBuilder().settings(transformed).build();
    }
}
