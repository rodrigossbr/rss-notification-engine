package br.com.rss.notificationengine.config;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.providers.ensure-sms-mock", havingValue = "true")
public class DemoSmsMockSeedRunner implements ApplicationRunner {

    private final ProviderConfigRepositoryPort repositoryPort;

    @Override
    public void run(ApplicationArguments args) {
        if (!repositoryPort.findByChannel(NotificationChannel.SMS).isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        ProviderConfig smsMock = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("sms-mock")
                .name("Mock SMS (Demonstração)")
                .channel(NotificationChannel.SMS)
                .type(ProviderType.MOCK)
                .enabled(true)
                .priority(10)
                .description("Simulador de SMS para demonstração pública. Envios reais de SMS não estão "
                        + "disponíveis porque não existe provedor 100% gratuito contínuo para SMS.")
                .settings(Map.of())
                .createdAt(now)
                .updatedAt(now)
                .build();

        repositoryPort.save(smsMock);
        log.info("Provedor sms-mock cadastrado automaticamente para o canal SMS no ambiente de demonstração.");
    }
}
