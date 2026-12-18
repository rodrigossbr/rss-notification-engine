package br.com.rss.notificationengine.adapters.out.mongodb;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.ProviderConfigDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.ProviderConfigMongoRepository;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ProviderConfigMongoAdapter implements ProviderConfigRepositoryPort {

    private final ProviderConfigMongoRepository repository;

    @Override
    public ProviderConfig save(ProviderConfig providerConfig) {
        return repository.save(ProviderConfigDocument.fromDomain(providerConfig)).toDomain();
    }

    @Override
    public Optional<ProviderConfig> findByCode(String code) {
        return repository.findByCode(code).map(ProviderConfigDocument::toDomain);
    }

    @Override
    public boolean existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public List<ProviderConfig> findAll() {
        return repository.findAll().stream()
                .map(ProviderConfigDocument::toDomain)
                .toList();
    }

    @Override
    public List<ProviderConfig> findByChannel(NotificationChannel channel) {
        return repository.findByChannel(channel).stream()
                .map(ProviderConfigDocument::toDomain)
                .toList();
    }

    @Override
    public void deleteByCode(String code) {
        repository.deleteByCode(code);
    }
}
