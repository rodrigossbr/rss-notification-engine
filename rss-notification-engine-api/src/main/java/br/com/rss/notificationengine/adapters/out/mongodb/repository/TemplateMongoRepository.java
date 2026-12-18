package br.com.rss.notificationengine.adapters.out.mongodb.repository;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.TemplateDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.UUID;

public interface TemplateMongoRepository extends MongoRepository<TemplateDocument, UUID> {

    Optional<TemplateDocument> findByTemplateKey(String templateKey);

    boolean existsByTemplateKey(String templateKey);

    void deleteByTemplateKey(String templateKey);
}
