package br.com.rss.notificationengine.adapters.out.mongodb;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.NotificationLogDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.entity.ProviderConfigDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.entity.TemplateDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.NotificationLogMongoRepository;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.ProviderConfigMongoRepository;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.TemplateMongoRepository;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplateSearchFilter;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MongoAdaptersTest {

    @Mock
    private NotificationLogMongoRepository logRepo;
    @Mock
    private TemplateMongoRepository templateRepo;
    @Mock
    private ProviderConfigMongoRepository providerRepo;
    @Mock
    private MongoTemplate mongoTemplate;

    @Test
    void shouldPersistSearchAndComputeStatsForNotificationLogs() {
        NotificationLogMongoAdapter adapter = new NotificationLogMongoAdapter(logRepo, mongoTemplate);
        UUID id = UUID.randomUUID();
        UUID sendId = UUID.randomUUID();
        NotificationLog log = NotificationLog.builder()
                .id(id)
                .sendId(sendId)
                .idempotencyKey("k1")
                .destination("a@b.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.SENT)
                .content(NotificationContent.builder().body("Hi").build())
                .createdAt(Instant.now())
                .build();
        NotificationLogDocument doc = NotificationLogDocument.fromDomain(log);

        when(logRepo.save(any())).thenReturn(doc);
        when(logRepo.findById(id)).thenReturn(Optional.of(doc));
        when(logRepo.findByIdempotencyKey("k1")).thenReturn(Optional.of(doc));
        when(logRepo.findBySendIdOrderByCreatedAtDesc(sendId)).thenReturn(List.of(doc));
        when(mongoTemplate.count(any(Query.class), eq(NotificationLogDocument.class))).thenReturn(2L);
        when(mongoTemplate.find(any(Query.class), eq(NotificationLogDocument.class))).thenReturn(List.of(doc));
        when(mongoTemplate.findDistinct(any(Query.class), eq("usedProvider"),
                eq(NotificationLogDocument.class), eq(String.class))).thenReturn(List.of("smtp-default"));

        assertThat(adapter.save(log).id()).isEqualTo(id);
        assertThat(adapter.findById(id)).isPresent();
        assertThat(adapter.findByIdempotencyKey("k1")).isPresent();
        assertThat(adapter.findBySendId(sendId)).hasSize(1);

        NotificationSearchFilter fullFilter = NotificationSearchFilter.builder()
                .sendId(sendId)
                .destination("a@b")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.SENT)
                .providerCode("smtp-default")
                .from(Instant.now().minusSeconds(60))
                .to(Instant.now())
                .build();
        Page<NotificationLog> page = adapter.search(fullFilter, PageRequest.of(0, 1));
        assertThat(page.getTotalElements()).isEqualTo(2L);
        assertThat(page.getContent()).hasSize(1);

        NotificationStats stats = adapter.getStats();
        assertThat(stats.total()).isEqualTo(2L);
        assertThat(stats.byProvider()).containsKey("smtp-default");
    }

    @Test
    void shouldPersistAndSearchTemplatesAndProviders() {
        TemplateMongoAdapter templateAdapter = new TemplateMongoAdapter(templateRepo, mongoTemplate);
        UUID tid = UUID.randomUUID();
        Template tpl = Template.builder()
                .id(tid)
                .templateKey("welcome")
                .name("Welcome")
                .channel(NotificationChannel.EMAIL)
                .bodyTemplate("Hi")
                .active(true)
                .build();
        TemplateDocument tDoc = TemplateDocument.fromDomain(tpl);

        when(templateRepo.save(any())).thenReturn(tDoc);
        when(templateRepo.findById(tid)).thenReturn(Optional.of(tDoc));
        when(templateRepo.findByTemplateKey("welcome")).thenReturn(Optional.of(tDoc));
        when(templateRepo.existsByTemplateKey("welcome")).thenReturn(true);
        when(mongoTemplate.count(any(Query.class), eq(TemplateDocument.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(TemplateDocument.class))).thenReturn(List.of(tDoc));

        assertThat(templateAdapter.save(tpl).getTemplateKey()).isEqualTo("welcome");
        assertThat(templateAdapter.findById(tid)).isPresent();
        assertThat(templateAdapter.findByTemplateKey("welcome")).isPresent();
        assertThat(templateAdapter.existsByTemplateKey("welcome")).isTrue();
        assertThat(templateAdapter.search(
                TemplateSearchFilter.builder().search("wel").channel(NotificationChannel.EMAIL).active(true).build(),
                PageRequest.of(0, 10)
        ).getContent()).hasSize(1);
        templateAdapter.deleteByTemplateKey("welcome");
        verify(templateRepo).deleteByTemplateKey("welcome");

        ProviderConfigMongoAdapter providerAdapter = new ProviderConfigMongoAdapter(providerRepo);
        ProviderConfig cfg = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("smtp-1")
                .name("SMTP")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.SMTP)
                .settings(Map.of("host", "localhost"))
                .build();
        ProviderConfigDocument pDoc = ProviderConfigDocument.fromDomain(cfg);

        when(providerRepo.save(any())).thenReturn(pDoc);
        when(providerRepo.findByCode("smtp-1")).thenReturn(Optional.of(pDoc));
        when(providerRepo.existsByCode("smtp-1")).thenReturn(true);
        when(providerRepo.findAll()).thenReturn(List.of(pDoc));
        when(providerRepo.findByChannel(NotificationChannel.EMAIL)).thenReturn(List.of(pDoc));

        assertThat(providerAdapter.save(cfg).getCode()).isEqualTo("smtp-1");
        assertThat(providerAdapter.findByCode("smtp-1")).isPresent();
        assertThat(providerAdapter.existsByCode("smtp-1")).isTrue();
        assertThat(providerAdapter.findAll()).hasSize(1);
        assertThat(providerAdapter.findByChannel(NotificationChannel.EMAIL)).hasSize(1);
        providerAdapter.deleteByCode("smtp-1");
        verify(providerRepo).deleteByCode("smtp-1");
    }
}
