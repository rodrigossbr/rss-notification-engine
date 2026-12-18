package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.adapters.out.providers.ProviderStrategyRegistry;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.DeliveryAttempt;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessNotificationUseCase {

    private final NotificationLogRepositoryPort logRepositoryPort;
    private final ManageProviderUseCase manageProviderUseCase;
    private final ProviderStrategyRegistry strategyRegistry;
    private final NotificationBrokerPort brokerPort;
    private final NotificationProperties properties;

    public NotificationLog execute(UUID notificationId) {
        NotificationLog current = logRepositoryPort.findById(notificationId).orElse(null);
        if (current == null) {
            log.warn("Notificação id={} não encontrada no banco ao consumir mensagem da fila. Ignorando.",
                    notificationId);
            return null;
        }
        if (current.status() == NotificationStatus.SENT) {
            log.info("Notificação id={} já foi enviada anteriormente. Ignorando duplicata.", notificationId);
            return current;
        }

        int attemptNumber = current.attemptCount() + 1;
        NotificationLog processing = current.toBuilder()
                .status(NotificationStatus.PROCESSING)
                .attemptCount(attemptNumber)
                .updatedAt(Instant.now())
                .build();
        processing = logRepositoryPort.save(processing);

        List<DeliveryAttempt> attempts = new ArrayList<>(processing.safeAttempts());
        List<ProviderConfig> providerChain;
        try {
            providerChain = manageProviderUseCase.resolveActiveChain(
                    processing.channel(),
                    processing.requestedProvider()
            );
        } catch (ProviderDeliveryException ex) {
            return handleFailure(processing, attempts, ex.getMessage(), ex.isRetryable());
        }

        boolean anyRetryableFailure = false;
        String lastError = "Falha desconhecida no envio.";

        for (ProviderConfig provider : providerChain) {
            long start = System.currentTimeMillis();
            try {
                NotificationProviderStrategy strategy = strategyRegistry.getStrategy(provider.getType());
                NotificationDispatchResult result = strategy.send(processing, provider);
                long duration = System.currentTimeMillis() - start;

                attempts.add(DeliveryAttempt.builder()
                        .attemptNumber(attemptNumber)
                        .providerCode(provider.getCode())
                        .providerType(provider.getType())
                        .success(true)
                        .providerMessageId(result.providerMessageId())
                        .durationMs(duration)
                        .attemptedAt(Instant.now())
                        .build());

                Instant now = Instant.now();
                NotificationLog sent = processing.toBuilder()
                        .status(NotificationStatus.SENT)
                        .usedProvider(provider.getCode())
                        .providerMessageId(result.providerMessageId())
                        .lastError(null)
                        .attempts(List.copyOf(attempts))
                        .sentAt(now)
                        .updatedAt(now)
                        .build();

                log.info("Notificação id={} entregue via provedor={} (tentativa={}, {}ms)",
                        sent.id(), provider.getCode(), attemptNumber, duration);
                return logRepositoryPort.save(sent);

            } catch (ProviderDeliveryException ex) {
                long duration = System.currentTimeMillis() - start;
                lastError = "[" + provider.getCode() + "] " + ex.getMessage();
                if (ex.isRetryable()) {
                    anyRetryableFailure = true;
                }
                attempts.add(DeliveryAttempt.builder()
                        .attemptNumber(attemptNumber)
                        .providerCode(provider.getCode())
                        .providerType(provider.getType())
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .durationMs(duration)
                        .attemptedAt(Instant.now())
                        .build());
                log.warn("Falha no provedor={} para notificação id={}: {}. Tentando fallback se disponível.",
                        provider.getCode(), processing.id(), ex.getMessage());

            } catch (Exception ex) {
                long duration = System.currentTimeMillis() - start;
                lastError = "[" + provider.getCode() + "] " + ex.getMessage();
                anyRetryableFailure = true;
                attempts.add(DeliveryAttempt.builder()
                        .attemptNumber(attemptNumber)
                        .providerCode(provider.getCode())
                        .providerType(provider.getType())
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .durationMs(duration)
                        .attemptedAt(Instant.now())
                        .build());
                log.warn("Erro inesperado no provedor={} para notificação id={}: {}",
                        provider.getCode(), processing.id(), ex.getMessage());
            }
        }

        return handleFailure(processing, attempts, lastError, anyRetryableFailure);
    }

    private NotificationLog handleFailure(
            NotificationLog processing,
            List<DeliveryAttempt> attempts,
            String errorMessage,
            boolean retryable
    ) {
        int maxAttempts = Math.max(1, processing.maxAttempts());
        boolean canRetry = retryable && processing.attemptCount() < maxAttempts;

        if (canRetry) {
            long delayMs = properties.getRetry().calculateDelayMs(processing.attemptCount());
            NotificationLog retrying = processing.toBuilder()
                    .status(NotificationStatus.RETRYING)
                    .lastError(errorMessage)
                    .attempts(List.copyOf(attempts))
                    .updatedAt(Instant.now())
                    .build();
            NotificationLog saved = logRepositoryPort.save(retrying);
            brokerPort.publishRetry(saved, delayMs);
            log.info("Notificação id={} agendada para retry ({}/{}) em {}ms.",
                    saved.id(), saved.attemptCount(), maxAttempts, delayMs);
            return saved;
        }

        NotificationLog dlqLog = processing.toBuilder()
                .status(NotificationStatus.DLQ)
                .lastError(errorMessage)
                .attempts(List.copyOf(attempts))
                .updatedAt(Instant.now())
                .build();
        NotificationLog saved = logRepositoryPort.save(dlqLog);
        brokerPort.publishToDlq(saved, errorMessage);
        log.error("Notificação id={} encaminhada para DLQ após {} tentativa(s). Motivo: {}",
                saved.id(), saved.attemptCount(), errorMessage);
        return saved;
    }
}
