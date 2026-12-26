package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.SendNotificationCommand;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.validation.SendNotificationValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SendNotificationUseCaseTest {

    @Mock
    private NotificationLogRepositoryPort logRepositoryPort;
    @Mock
    private NotificationBrokerPort brokerPort;

    private SendNotificationUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new SendNotificationUseCase(
                logRepositoryPort,
                brokerPort,
                new SendNotificationValidator(),
                new NotificationProperties()
        );
    }

    @Test
    void shouldReturnExistingLogWhenIdempotencyKeyMatches() {
        NotificationLog existing = NotificationLog.builder()
                .id(UUID.randomUUID())
                .idempotencyKey("idem-1")
                .status(NotificationStatus.QUEUED)
                .build();
        when(logRepositoryPort.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        SendNotificationCommand cmd = SendNotificationCommand.builder()
                .idempotencyKey("idem-1")
                .channel(NotificationChannel.EMAIL)
                .destination("user@example.com")
                .content(NotificationContent.builder().body("Hello").build())
                .build();

        NotificationLog result = useCase.execute(cmd);

        assertThat(result.id()).isEqualTo(existing.id());
        verify(brokerPort, never()).publish(any());
    }

    @Test
    void shouldPersistAndPublishNotificationToBroker() {
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SendNotificationCommand cmd = SendNotificationCommand.builder()
                .channel(NotificationChannel.EMAIL)
                .destination("user@example.com")
                .providerCode("SMTP-MAILPIT")
                .content(NotificationContent.builder()
                        .subject("Olá Rodrigo")
                        .body("<p>Bem-vindo, Rodrigo!</p>")
                        .html(true)
                        .build())
                .build();

        NotificationLog result = useCase.execute(cmd);

        assertThat(result.status()).isEqualTo(NotificationStatus.QUEUED);
        assertThat(result.requestedProvider()).isEqualTo("smtp-mailpit");
        assertThat(result.content().subject()).isEqualTo("Olá Rodrigo");
        assertThat(result.content().body()).isEqualTo("<p>Bem-vindo, Rodrigo!</p>");
        assertThat(result.content().html()).isTrue();
        verify(brokerPort).publish(any());
    }

    @Test
    void shouldMarkFailedWhenBrokerThrowsException() {
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("Rabbit down")).when(brokerPort).publish(any());

        SendNotificationCommand cmd = SendNotificationCommand.builder()
                .channel(NotificationChannel.PUSH)
                .destination("alerts")
                .content(NotificationContent.builder().body("Ping").build())
                .build();

        assertThatThrownBy(() -> useCase.execute(cmd))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Rabbit down");

        verify(logRepositoryPort, times(2)).save(any());
    }

    @Test
    void shouldExecuteBatchAndRejectEmptyBatch() {
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> useCase.executeBatch(List.of())).isInstanceOf(BusinessException.class);

        SendNotificationCommand cmd = SendNotificationCommand.builder()
                .channel(NotificationChannel.PUSH)
                .destination("alerts")
                .content(NotificationContent.builder().body("Ping").build())
                .build();

        List<NotificationLog> results = useCase.executeBatch(List.of(cmd, cmd));
        assertThat(results).hasSize(2);

        List<SendNotificationCommand> tooMany = java.util.Collections.nCopies(101, cmd);
        assertThatThrownBy(() -> useCase.executeBatch(tooMany)).isInstanceOf(BusinessException.class);
    }
}
