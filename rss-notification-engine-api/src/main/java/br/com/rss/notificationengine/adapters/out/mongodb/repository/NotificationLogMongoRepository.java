package br.com.rss.notificationengine.adapters.out.mongodb.repository;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.NotificationLogDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationLogMongoRepository extends MongoRepository<NotificationLogDocument, UUID> {

    Optional<NotificationLogDocument> findByIdempotencyKey(String idempotencyKey);

    Optional<NotificationLogDocument> findByProviderMessageId(String providerMessageId);

    List<NotificationLogDocument> findBySendIdOrderByCreatedAtDesc(UUID sendId);
}
