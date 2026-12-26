package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.adapters.out.providers.MockNotificationProviderAdapter;
import br.com.rss.notificationengine.adapters.out.providers.ProviderStrategyRegistry;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.DuplicateResourceException;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.exception.ProviderReadOnlyException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import br.com.rss.notificationengine.core.validation.ProviderConfigValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManagementAndQueryUseCasesTest {

    @Mock
    private NotificationLogRepositoryPort logRepositoryPort;
    @Mock
    private NotificationBrokerPort brokerPort;
    @Mock
    private ProviderConfigRepositoryPort providerRepositoryPort;

    private QueryNotificationLogUseCase queryUseCase;
    private ManageProviderUseCase providerUseCase;

    @BeforeEach
    void setUp() {
        queryUseCase = new QueryNotificationLogUseCase(logRepositoryPort, brokerPort);
        providerUseCase = new ManageProviderUseCase(
                providerRepositoryPort,
                new ProviderConfigValidator(),
                new ProviderStrategyRegistry(List.of(new MockNotificationProviderAdapter())),
                new NotificationProperties()
        );
    }

    @Test
    void shouldQueryAndReplayNotifications() {
        UUID id = UUID.randomUUID();
        UUID sendId = UUID.randomUUID();
        NotificationLog dlq = NotificationLog.builder()
                .id(id).sendId(sendId).status(NotificationStatus.DLQ).attemptCount(3).build();

        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(dlq));
        when(logRepositoryPort.findBySendId(sendId)).thenReturn(List.of(dlq));
        when(logRepositoryPort.search(any(), any())).thenReturn(new PageImpl<>(List.of(dlq)));
        when(logRepositoryPort.getStats()).thenReturn(NotificationStats.builder().total(1).build());
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(queryUseCase.findById(id).id()).isEqualTo(id);
        assertThat(queryUseCase.findBySendId(sendId)).hasSize(1);
        assertThat(queryUseCase.search(NotificationSearchFilter.builder().build(), PageRequest.of(0, 10)))
                .hasSize(1);
        assertThat(queryUseCase.getStats().total()).isEqualTo(1);

        NotificationLog replayed = queryUseCase.replay(id, "RESEND-1");
        assertThat(replayed.status()).isEqualTo(NotificationStatus.QUEUED);
        assertThat(replayed.requestedProvider()).isEqualTo("resend-1");
        assertThat(replayed.attemptCount()).isZero();
        verify(brokerPort).publish(replayed);

        NotificationLog sent = dlq.toBuilder().status(NotificationStatus.SENT).build();
        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(sent));
        assertThatThrownBy(() -> queryUseCase.replay(id, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void shouldManageProvidersEntirelyInDatabaseWithPriorityAndSecretMasking() {
        ProviderConfig dbResend = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("resend-prod")
                .name("Resend")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .enabled(true)
                .priority(10)
                .settings(Map.of("apiKey", "re_secret_987654", "from", "no-reply@rss.dev"))
                .build();
        ProviderConfig dbMock = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("email-mock")
                .name("Mock Email")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.MOCK)
                .enabled(true)
                .priority(50)
                .settings(Map.of())
                .build();

        when(providerRepositoryPort.findByChannel(NotificationChannel.EMAIL)).thenReturn(List.of(dbMock, dbResend));
        when(providerRepositoryPort.findByChannel(NotificationChannel.SMS)).thenReturn(List.of());
        when(providerRepositoryPort.findByCode("resend-prod")).thenReturn(Optional.of(dbResend));
        when(providerRepositoryPort.findByCode("email-mock")).thenReturn(Optional.of(dbMock));

        List<ProviderConfig> allProviders = providerUseCase.listEffective(null);
        assertThat(allProviders).isEmpty();

        List<ProviderConfig> effective = providerUseCase.listEffective(NotificationChannel.EMAIL);
        assertThat(effective).extracting(ProviderConfig::getCode)
                .containsExactly("resend-prod", "email-mock");

        Map<String, String> masked = providerUseCase.maskSecrets(dbResend);
        assertThat(masked.get("apiKey")).isEqualTo("****7654");
        assertThat(masked.get("from")).isEqualTo("no-reply@rss.dev");
        assertThat(providerUseCase.maskSecrets(dbMock)).isEmpty();

        when(providerRepositoryPort.existsByCode("resend-prod")).thenReturn(true);
        assertThatThrownBy(() -> providerUseCase.create(dbResend))
                .isInstanceOf(DuplicateResourceException.class);

        when(providerRepositoryPort.existsByCode("new-mock")).thenReturn(false);
        when(providerRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ProviderConfig created = providerUseCase.create(dbMock.toBuilder().code("NEW-MOCK").build());
        assertThat(created.getCode()).isEqualTo("new-mock");

        ProviderConfig updatedPreservingSecret = providerUseCase.update("resend-prod", dbResend.toBuilder()
                .priority(5)
                .settings(Map.of("apiKey", "****7654", "from", "new@rss.dev"))
                .build());
        assertThat(updatedPreservingSecret.setting("apiKey")).isEqualTo("re_secret_987654");
        assertThat(updatedPreservingSecret.setting("from")).isEqualTo("new@rss.dev");

        ProviderConfig toggled = providerUseCase.toggleEnabled("email-mock", false);
        assertThat(toggled.isEnabled()).isFalse();

        NotificationDispatchResult testResult = providerUseCase.testProvider("email-mock", "a@b.com", null, null);
        assertThat(testResult.providerType()).isEqualTo(ProviderType.MOCK);
        NotificationDispatchResult customTest = providerUseCase.testProvider("email-mock", "a@b.com", "Sub", "Msg");
        assertThat(customTest.providerType()).isEqualTo(ProviderType.MOCK);

        assertThatThrownBy(() -> providerUseCase.testProvider("email-mock", " ", null, null))
                .isInstanceOf(BusinessException.class);
        when(providerRepositoryPort.findByCode("disabled-mock"))
                .thenReturn(Optional.of(dbMock.toBuilder().code("disabled-mock").enabled(false).build()));
        assertThatThrownBy(() -> providerUseCase.testProvider("disabled-mock", "a@b.com", null, null))
                .isInstanceOf(BusinessException.class);
        when(providerRepositoryPort.findByChannel(NotificationChannel.PUSH))
                .thenReturn(List.of(dbMock.toBuilder().code("disabled-push").channel(NotificationChannel.PUSH)
                        .enabled(false).build()));
        assertThatThrownBy(() -> providerUseCase.resolveActiveChain(NotificationChannel.PUSH, "disabled-push"))
                .isInstanceOf(ProviderDeliveryException.class);

        assertThatThrownBy(() -> providerUseCase.resolveActiveChain(NotificationChannel.SMS, null))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> providerUseCase.resolveActiveChain(NotificationChannel.EMAIL, "unknown"))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> providerUseCase.findByCode(" "))
                .isInstanceOf(BusinessException.class);

        providerUseCase.delete("resend-prod");
        verify(providerRepositoryPort).deleteByCode("resend-prod");

        when(providerRepositoryPort.existsByCode("missing")).thenReturn(false);
        assertThatThrownBy(() -> providerUseCase.delete("missing")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldEnforceReadOnlyModeAndHideAllSettings() {
        NotificationProperties readOnlyProps = new NotificationProperties();
        readOnlyProps.getProviders().setReadOnly(true);

        ManageProviderUseCase readOnlyUseCase = new ManageProviderUseCase(
                providerRepositoryPort,
                new ProviderConfigValidator(),
                new ProviderStrategyRegistry(List.of(new MockNotificationProviderAdapter())),
                readOnlyProps
        );

        ProviderConfig sample = ProviderConfig.builder()
                .code("resend-prod")
                .name("Resend")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .enabled(true)
                .priority(10)
                .settings(Map.of("apiKey", "re_secret_987654", "from", "no-reply@rss.dev"))
                .build();

        assertThat(readOnlyUseCase.isReadOnly()).isTrue();
        assertThat(readOnlyUseCase.maskSecrets(sample)).isEmpty();
        assertThatThrownBy(() -> readOnlyUseCase.create(sample))
                .isInstanceOf(ProviderReadOnlyException.class);
        assertThatThrownBy(() -> readOnlyUseCase.update("resend-prod", sample))
                .isInstanceOf(ProviderReadOnlyException.class);
        assertThatThrownBy(() -> readOnlyUseCase.toggleEnabled("resend-prod", false))
                .isInstanceOf(ProviderReadOnlyException.class);
        assertThatThrownBy(() -> readOnlyUseCase.delete("resend-prod"))
                .isInstanceOf(ProviderReadOnlyException.class);
    }
}
