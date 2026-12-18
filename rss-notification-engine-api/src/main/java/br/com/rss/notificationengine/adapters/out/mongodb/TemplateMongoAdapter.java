package br.com.rss.notificationengine.adapters.out.mongodb;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.TemplateDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.TemplateMongoRepository;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplateSearchFilter;
import br.com.rss.notificationengine.core.ports.out.TemplateRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class TemplateMongoAdapter implements TemplateRepositoryPort {

    private final TemplateMongoRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public Template save(Template template) {
        return repository.save(TemplateDocument.fromDomain(template)).toDomain();
    }

    @Override
    public Optional<Template> findById(UUID id) {
        return repository.findById(id).map(TemplateDocument::toDomain);
    }

    @Override
    public Optional<Template> findByTemplateKey(String templateKey) {
        return repository.findByTemplateKey(templateKey).map(TemplateDocument::toDomain);
    }

    @Override
    public boolean existsByTemplateKey(String templateKey) {
        return repository.existsByTemplateKey(templateKey);
    }

    @Override
    public Page<Template> search(TemplateSearchFilter filter, Pageable pageable) {
        Query query = new Query();
        if (filter != null) {
            List<Criteria> criteria = new ArrayList<>();
            if (filter.search() != null && !filter.search().isBlank()) {
                String escaped = Pattern.quote(filter.search().trim());
                criteria.add(new Criteria().orOperator(
                        Criteria.where("templateKey").regex(escaped, "i"),
                        Criteria.where("name").regex(escaped, "i"),
                        Criteria.where("description").regex(escaped, "i")
                ));
            }
            if (filter.channel() != null) {
                criteria.add(Criteria.where("channel").is(filter.channel()));
            }
            if (filter.active() != null) {
                criteria.add(Criteria.where("active").is(filter.active()));
            }
            if (!criteria.isEmpty()) {
                query.addCriteria(new Criteria().andOperator(criteria));
            }
        }

        long total = mongoTemplate.count(query, TemplateDocument.class);
        if (pageable.getSort().isUnsorted()) {
            query.with(Sort.by(Sort.Direction.ASC, "templateKey"));
        }
        query.with(pageable);

        List<Template> items = mongoTemplate.find(query, TemplateDocument.class).stream()
                .map(TemplateDocument::toDomain)
                .toList();

        return new PageImpl<>(items, pageable, total);
    }

    @Override
    public void deleteByTemplateKey(String templateKey) {
        repository.deleteByTemplateKey(templateKey);
    }
}
