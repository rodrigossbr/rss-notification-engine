package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.adapters.out.providers.ProviderStrategyRegistry;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessNotificationUseCaseTest {

    @Mock
    private NotificationLogRepositoryPort logRepositoryPort;
    @Mock
    private ManageProviderUseCase manageProviderUseCase;
    @Mock
    private NotificationBrokerPort brokerPort;
    @Mock
    private NotificationProviderStrategy smtpStrategy;
    @Mock
    private NotificationProviderStrategy mockStrategy;

    private ProcessNotificationUseCase useCase;

    @BeforeEach
    void setUp() {
        when(smtpStrategy.getType()).thenReturn(ProviderType.SMTP);
        when(mockStrategy.getType()).thenReturn(ProviderType.MOCK);
        ProviderStrategyRegistry registry = new ProviderStrategyRegistry(List.of(smtpStrategy, mockStrategy));
        useCase = new ProcessNotificationUseCase(
                logRepositoryPort,
                manageProviderUseCase,
                registry,
                brokerPort,
                new NotificationProperties()
        );
    }

    @Test
    void shouldIgnoreMissingOrAlreadySentNotifications() {
        UUID missingId = UUID.randomUUID();
        when(logRepositoryPort.findById(missingId)).thenReturn(Optional.empty());
        assertThat(useCase.execute(missingId)).isNull();

        UUID sentId = UUID.randomUUID();
        NotificationLog alreadySent = NotificationLog.builder()
                .id(sentId)
                .status(NotificationStatus.SENT)
                .build();
        when(logRepositoryPort.findById(sentId)).thenReturn(Optional.of(alreadySent));
        assertThat(useCase.execute(sentId).status()).isEqualTo(NotificationStatus.SENT);
        verify(logRepositoryPort, never()).save(any());
    }

    @Test
    void shouldFallbackToSecondaryProviderWhenPrimaryFails() {
        UUID id = UUID.randomUUID();
        NotificationLog queued = baseLog(id, 0, 3);
        ProviderConfig primary = ProviderConfig.builder().code("smtp-1").type(ProviderType.SMTP).build();
        ProviderConfig fallback = ProviderConfig.builder().code("mock-1").type(ProviderType.MOCK).build();

        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(queued));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(manageProviderUseCase.resolveActiveChain(NotificationChannel.EMAIL, null))
                .thenReturn(List.of(primary, fallback));
        when(smtpStrategy.send(any(), eq(primary)))
                .thenThrow(new ProviderDeliveryException("smtp-1", "SMTP timeout", true));
        when(mockStrategy.send(any(), eq(fallback)))
                .thenReturn(NotificationDispatchResult.builder()
                        .providerCode("mock-1")
                        .providerType(ProviderType.MOCK)
                        .providerMessageId("msg-99")
                        .build());

        NotificationLog result = useCase.execute(id);

        assertThat(result.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(result.usedProvider()).isEqualTo("mock-1");
        assertThat(result.providerMessageId()).isEqualTo("msg-99");
        assertThat(result.attempts()).hasSize(2);
        assertThat(result.attempts().get(0).success()).isFalse();
        assertThat(result.attempts().get(1).success()).isTrue();
    }

    @Test
    void shouldScheduleRetryWhenRetryableAndAttemptsRemain() {
        UUID id = UUID.randomUUID();
        NotificationLog queued = baseLog(id, 0, 3);
        ProviderConfig primary = ProviderConfig.builder().code("smtp-1").type(ProviderType.SMTP).build();

        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(queued));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(manageProviderUseCase.resolveActiveChain(NotificationChannel.EMAIL, null))
                .thenReturn(List.of(primary));
        when(smtpStrategy.send(any(), eq(primary)))
                .thenThrow(new RuntimeException("Connection reset"));

        NotificationLog result = useCase.execute(id);

        assertThat(result.status()).isEqualTo(NotificationStatus.RETRYING);
        assertThat(result.attemptCount()).isEqualTo(1);
        verify(brokerPort).publishRetry(any(), anyLong());
        verify(brokerPort, never()).publishToDlq(any(), any());
    }

    @Test
    void shouldSendToDlqWhenNonRetryableOrMaxAttemptsExhausted() {
        UUID id = UUID.randomUUID();
        NotificationLog queued = baseLog(id, 2, 3);
        ProviderConfig primary = ProviderConfig.builder().code("smtp-1").type(ProviderType.SMTP).build();

        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(queued));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(manageProviderUseCase.resolveActiveChain(NotificationChannel.EMAIL, null))
                .thenReturn(List.of(primary));
        when(smtpStrategy.send(any(), eq(primary)))
                .thenThrow(new ProviderDeliveryException("smtp-1", "Invalid credentials", false));

        NotificationLog result = useCase.execute(id);

        assertThat(result.status()).isEqualTo(NotificationStatus.DLQ);
        verify(brokerPort).publishToDlq(any(), any());
        verify(brokerPort, never()).publishRetry(any(), anyLong());
    }

    @Test
    void shouldSendToDlqWhenNoActiveProvidersExist() {
        UUID id = UUID.randomUUID();
        NotificationLog queued = baseLog(id, 0, 3);

        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(queued));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(manageProviderUseCase.resolveActiveChain(NotificationChannel.EMAIL, null))
                .thenThrow(new ProviderDeliveryException("none", "No providers", false));

        NotificationLog result = useCase.execute(id);

        assertThat(result.status()).isEqualTo(NotificationStatus.DLQ);
        verify(brokerPort).publishToDlq(any(), eq("No providers"));
    }

    private NotificationLog baseLog(UUID id, int attempts, int maxAttempts) {
        return NotificationLog.builder()
                .id(id)
                .sendId(UUID.randomUUID())
                .channel(NotificationChannel.EMAIL)
                .destination("user@example.com")
                .content(NotificationContent.builder().subject("Hi").body("Body").build())
                .status(NotificationStatus.QUEUED)
                .attemptCount(attempts)
                .maxAttempts(maxAttempts)
                .build();
    }
}
