package br.com.rss.notificationengine.adapters.out.mongodb;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.NotificationLogDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.NotificationLogMongoRepository;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class NotificationLogMongoAdapter implements NotificationLogRepositoryPort {

    private final NotificationLogMongoRepository repository;
    private final MongoTemplate mongoTemplate;

    @Override
    public NotificationLog save(NotificationLog notificationLog) {
        NotificationLogDocument saved = repository.save(NotificationLogDocument.fromDomain(notificationLog));
        return saved.toDomain();
    }

    @Override
    public Optional<NotificationLog> findById(UUID id) {
        return repository.findById(id).map(NotificationLogDocument::toDomain);
    }

    @Override
    public Optional<NotificationLog> findByIdempotencyKey(String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey).map(NotificationLogDocument::toDomain);
    }

    @Override
    public Optional<NotificationLog> findByProviderMessageId(String providerMessageId) {
        return repository.findByProviderMessageId(providerMessageId).map(NotificationLogDocument::toDomain);
    }

    @Override
    public List<NotificationLog> findBySendId(UUID sendId) {
        return repository.findBySendIdOrderByCreatedAtDesc(sendId).stream()
                .map(NotificationLogDocument::toDomain)
                .toList();
    }

    @Override
    public Page<NotificationLog> search(NotificationSearchFilter filter, Pageable pageable) {
        Query query = buildQuery(filter);
        long total = mongoTemplate.count(query, NotificationLogDocument.class);

        if (pageable.getSort().isUnsorted()) {
            query.with(Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        query.with(pageable);

        List<NotificationLog> items = mongoTemplate.find(query, NotificationLogDocument.class).stream()
                .map(NotificationLogDocument::toDomain)
                .toList();

        return new PageImpl<>(items, pageable, total);
    }

    @Override
    public NotificationStats getStats() {
        long total = mongoTemplate.count(new Query(), NotificationLogDocument.class);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (NotificationStatus status : NotificationStatus.values()) {
            long count = mongoTemplate.count(
                    Query.query(Criteria.where("status").is(status)),
                    NotificationLogDocument.class
            );
            byStatus.put(status.name(), count);
        }

        Map<String, Long> byChannel = new LinkedHashMap<>();
        for (NotificationChannel channel : NotificationChannel.values()) {
            long count = mongoTemplate.count(
                    Query.query(Criteria.where("channel").is(channel)),
                    NotificationLogDocument.class
            );
            byChannel.put(channel.name(), count);
        }

        Map<String, Long> byProvider = new LinkedHashMap<>();
        List<String> providers = mongoTemplate.findDistinct(
                Query.query(Criteria.where("usedProvider").ne(null)),
                "usedProvider",
                NotificationLogDocument.class,
                String.class
        );
        for (String provider : providers) {
            long count = mongoTemplate.count(
                    Query.query(Criteria.where("usedProvider").is(provider)),
                    NotificationLogDocument.class
            );
            byProvider.put(provider, count);
        }

        Instant last24h = Instant.now().minus(24, ChronoUnit.HOURS);
        long sentLast24h = mongoTemplate.count(
                Query.query(Criteria.where("status")
                        .in(NotificationStatus.SENT, NotificationStatus.DELIVERED, NotificationStatus.READ)
                        .and("createdAt").gte(last24h)),
                NotificationLogDocument.class
        );
        long failedLast24h = mongoTemplate.count(
                Query.query(Criteria.where("status")
                        .in(NotificationStatus.FAILED, NotificationStatus.DLQ, NotificationStatus.BOUNCED)
                        .and("createdAt").gte(last24h)),
                NotificationLogDocument.class
        );

        return NotificationStats.builder()
                .total(total)
                .byStatus(byStatus)
                .byChannel(byChannel)
                .byProvider(byProvider)
                .sentLast24Hours(sentLast24h)
                .failedLast24Hours(failedLast24h)
                .build();
    }

    private Query buildQuery(NotificationSearchFilter filter) {
        Query query = new Query();
        if (filter == null) {
            return query;
        }
        List<Criteria> criteriaList = new ArrayList<>();
        if (filter.sendId() != null) {
            criteriaList.add(Criteria.where("sendId").is(filter.sendId()));
        }
        if (filter.destination() != null && !filter.destination().isBlank()) {
            criteriaList.add(Criteria.where("destination")
                    .regex(Pattern.quote(filter.destination().trim()), "i"));
        }
        if (filter.channel() != null) {
            criteriaList.add(Criteria.where("channel").is(filter.channel()));
        }
        if (filter.status() != null) {
            criteriaList.add(Criteria.where("status").is(filter.status()));
        }
        if (filter.providerCode() != null && !filter.providerCode().isBlank()) {
            String provider = filter.providerCode().trim().toLowerCase();
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("usedProvider").is(provider),
                    Criteria.where("requestedProvider").is(provider)
            ));
        }
        if (filter.from() != null && filter.to() != null) {
            criteriaList.add(Criteria.where("createdAt").gte(filter.from()).lte(filter.to()));
        } else if (filter.from() != null) {
            criteriaList.add(Criteria.where("createdAt").gte(filter.from()));
        } else if (filter.to() != null) {
            criteriaList.add(Criteria.where("createdAt").lte(filter.to()));
        }

        if (!criteriaList.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteriaList));
        }
        return query;
    }
}
