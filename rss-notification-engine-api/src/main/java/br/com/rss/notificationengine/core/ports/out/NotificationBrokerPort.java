package br.com.rss.notificationengine.core.ports.out;

import br.com.rss.notificationengine.core.domain.NotificationLog;

public interface NotificationBrokerPort {

    void publish(NotificationLog notification);

    void publishRetry(NotificationLog notification, long delayMs);

    void publishToDlq(NotificationLog notification, String reason);
}
