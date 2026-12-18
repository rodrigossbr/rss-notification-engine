package br.com.rss.notificationengine.core.ports.out;

import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;

public interface NotificationProviderStrategy {

    ProviderType getType();

    NotificationDispatchResult send(NotificationLog notification, ProviderConfig config);
}
