package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
public class MockNotificationProviderAdapter implements NotificationProviderStrategy {

    @Override
    public ProviderType getType() {
        return ProviderType.MOCK;
    }

    @Override
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        boolean simulateFailure = config.settingAsBoolean("simulateFailure", false);
        if (simulateFailure) {
            boolean retryable = config.settingAsBoolean("simulateRetryable", true);
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Falha simulada pelo provedor MOCK '" + config.getCode() + "'.",
                    retryable
            );
        }

        String messageId = "mock-" + UUID.randomUUID();
        log.info("[MOCK PROVIDER: {}] Canal={} | Destino={} | Assunto={} | Corpo={} | MessageId={}",
                config.getCode(),
                notification.channel(),
                notification.destination(),
                notification.content().subject(),
                notification.content().body(),
                messageId);

        return NotificationDispatchResult.builder()
                .providerCode(config.getCode())
                .providerType(ProviderType.MOCK)
                .providerMessageId(messageId)
                .rawResponse("Simulated delivery OK")
                .build();
    }
}
