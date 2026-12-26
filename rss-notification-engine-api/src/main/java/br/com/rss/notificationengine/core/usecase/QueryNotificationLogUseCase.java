package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class QueryNotificationLogUseCase {

    private final NotificationLogRepositoryPort repositoryPort;
    private final NotificationBrokerPort brokerPort;

    public NotificationLog findById(UUID id) {
        return repositoryPort.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notificação não encontrada: " + id));
    }

    public List<NotificationLog> findBySendId(UUID sendId) {
        return repositoryPort.findBySendId(sendId);
    }

    public Page<NotificationLog> search(NotificationSearchFilter filter, Pageable pageable) {
        return repositoryPort.search(filter, pageable);
    }

    public NotificationStats getStats() {
        return repositoryPort.getStats();
    }

    public NotificationLog replay(UUID id, String overrideProviderCode) {
        NotificationLog existing = findById(id);
        if (existing.status() != NotificationStatus.FAILED
                && existing.status() != NotificationStatus.DLQ
                && existing.status() != NotificationStatus.BOUNCED) {
            throw new BusinessException(
                    "Apenas notificações com status FAILED, DLQ ou BOUNCED podem ser reprocessadas. Status atual: "
                            + existing.status()
            );
        }

        String provider = (overrideProviderCode != null && !overrideProviderCode.isBlank())
                ? overrideProviderCode.trim().toLowerCase()
                : existing.requestedProvider();

        NotificationLog requeued = existing.toBuilder()
                .status(NotificationStatus.QUEUED)
                .requestedProvider(provider)
                .attemptCount(0)
                .lastError(null)
                .updatedAt(Instant.now())
                .build();

        NotificationLog saved = repositoryPort.save(requeued);
        brokerPort.publish(saved);
        log.info("Notificação id={} reenfileirada manualmente (replay) com provider={}", saved.id(), provider);
        return saved;
    }
}
