package br.com.rss.notificationengine.adapters.out.mongodb.repository;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.ProviderConfigDocument;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProviderConfigMongoRepository extends MongoRepository<ProviderConfigDocument, UUID> {

    Optional<ProviderConfigDocument> findByCode(String code);

    boolean existsByCode(String code);

    List<ProviderConfigDocument> findByChannel(NotificationChannel channel);

    void deleteByCode(String code);
}
