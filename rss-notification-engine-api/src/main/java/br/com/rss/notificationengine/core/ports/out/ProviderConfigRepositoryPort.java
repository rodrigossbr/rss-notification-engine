package br.com.rss.notificationengine.core.ports.out;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;

import java.util.List;
import java.util.Optional;

public interface ProviderConfigRepositoryPort {

    ProviderConfig save(ProviderConfig providerConfig);

    Optional<ProviderConfig> findByCode(String code);

    boolean existsByCode(String code);

    List<ProviderConfig> findAll();

    List<ProviderConfig> findByChannel(NotificationChannel channel);

    long count();

    void deleteByCode(String code);
}
