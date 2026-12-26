package br.com.rss.notificationengine.core.ports.out;

import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationLogRepositoryPort {

    NotificationLog save(NotificationLog notificationLog);

    Optional<NotificationLog> findById(UUID id);

    Optional<NotificationLog> findByIdempotencyKey(String idempotencyKey);

    Optional<NotificationLog> findByProviderMessageId(String providerMessageId);

    List<NotificationLog> findBySendId(UUID sendId);

    Page<NotificationLog> search(NotificationSearchFilter filter, Pageable pageable);

    NotificationStats getStats();
}
