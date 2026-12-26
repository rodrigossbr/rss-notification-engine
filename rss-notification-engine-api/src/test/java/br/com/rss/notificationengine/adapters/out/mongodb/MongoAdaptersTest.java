package br.com.rss.notificationengine.adapters.out.mongodb;

import br.com.rss.notificationengine.adapters.out.mongodb.entity.NotificationLogDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.entity.ProviderConfigDocument;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.NotificationLogMongoRepository;
import br.com.rss.notificationengine.adapters.out.mongodb.repository.ProviderConfigMongoRepository;
import br.com.rss.notificationengine.adapters.out.security.AesGcmSecretCryptoAdapter;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
        when(logRepo.findByProviderMessageId("msg-1")).thenReturn(Optional.of(doc));
        when(logRepo.findBySendIdOrderByCreatedAtDesc(sendId)).thenReturn(List.of(doc));
        when(mongoTemplate.count(any(Query.class), eq(NotificationLogDocument.class))).thenReturn(2L);
        when(mongoTemplate.find(any(Query.class), eq(NotificationLogDocument.class))).thenReturn(List.of(doc));
        when(mongoTemplate.findDistinct(any(Query.class), eq("usedProvider"),
                eq(NotificationLogDocument.class), eq(String.class))).thenReturn(List.of("smtp-mailpit"));

        assertThat(adapter.save(log).id()).isEqualTo(id);
        assertThat(adapter.findById(id)).isPresent();
        assertThat(adapter.findByIdempotencyKey("k1")).isPresent();
        assertThat(adapter.findByProviderMessageId("msg-1")).isPresent();
        assertThat(adapter.findBySendId(sendId)).hasSize(1);

        assertThat(adapter.search(null, PageRequest.of(0, 1)).getContent()).hasSize(1);
        assertThat(adapter.search(NotificationSearchFilter.builder()
                .from(Instant.now().minusSeconds(60)).build(), PageRequest.of(0, 1)).getContent()).hasSize(1);
        assertThat(adapter.search(NotificationSearchFilter.builder()
                .to(Instant.now()).build(), PageRequest.of(0, 1)).getContent()).hasSize(1);

        NotificationSearchFilter fullFilter = NotificationSearchFilter.builder()
                .sendId(sendId)
                .destination("a@b")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.SENT)
                .providerCode("smtp-mailpit")
                .from(Instant.now().minusSeconds(60))
                .to(Instant.now())
                .build();
        Page<NotificationLog> page = adapter.search(fullFilter, PageRequest.of(0, 1));
        assertThat(page.getTotalElements()).isEqualTo(2L);
        assertThat(page.getContent()).hasSize(1);

        NotificationStats stats = adapter.getStats();
        assertThat(stats.total()).isEqualTo(2L);
        assertThat(stats.byProvider()).containsKey("smtp-mailpit");
    }

    @Test
    void shouldPersistProvidersEncryptingSecretsAtRestAndDecryptingOnRead() {
        NotificationProperties props = new NotificationProperties();
        props.getSecurity().setEncryptionKey("mongo-adapter-test-key");
        AesGcmSecretCryptoAdapter crypto = new AesGcmSecretCryptoAdapter(props);
        ProviderConfigMongoAdapter providerAdapter = new ProviderConfigMongoAdapter(providerRepo, crypto);

        ProviderConfig cfg = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("resend-1")
                .name("Resend")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .settings(Map.of("apiKey", "re_live_secret_9999", "from", "hi@rss.dev"))
                .build();

        when(providerRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ProviderConfig saved = providerAdapter.save(cfg);

        ArgumentCaptor<ProviderConfigDocument> captor = ArgumentCaptor.forClass(ProviderConfigDocument.class);
        verify(providerRepo).save(captor.capture());
        ProviderConfigDocument storedDoc = captor.getValue();
        assertThat(storedDoc.getSettings().get("apiKey")).startsWith(AesGcmSecretCryptoAdapter.ENCRYPTED_PREFIX);
        assertThat(storedDoc.getSettings().get("apiKey")).doesNotContain("re_live_secret_9999");
        assertThat(storedDoc.getSettings().get("from")).isEqualTo("hi@rss.dev");
        assertThat(saved.setting("apiKey")).isEqualTo("re_live_secret_9999");

        when(providerRepo.findByCode("resend-1")).thenReturn(Optional.of(storedDoc));
        when(providerRepo.existsByCode("resend-1")).thenReturn(true);
        when(providerRepo.findAll()).thenReturn(List.of(storedDoc));
        when(providerRepo.findByChannel(NotificationChannel.EMAIL)).thenReturn(List.of(storedDoc));
        when(providerRepo.count()).thenReturn(1L);

        assertThat(providerAdapter.findByCode("resend-1")).get()
                .extracting(p -> p.setting("apiKey"))
                .isEqualTo("re_live_secret_9999");
        assertThat(providerAdapter.existsByCode("resend-1")).isTrue();
        assertThat(providerAdapter.findAll()).hasSize(1);
        assertThat(providerAdapter.findByChannel(NotificationChannel.EMAIL)).hasSize(1);
        assertThat(providerAdapter.count()).isEqualTo(1L);
        providerAdapter.deleteByCode("resend-1");
        verify(providerRepo).deleteByCode("resend-1");

        ProviderConfig noSettings = cfg.toBuilder().code("empty-cfg").settings(null).build();
        assertThat(providerAdapter.save(noSettings).getSettings()).isEmpty();
    }
}
