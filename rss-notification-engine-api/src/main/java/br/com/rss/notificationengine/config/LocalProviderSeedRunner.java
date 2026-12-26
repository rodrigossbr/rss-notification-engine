package br.com.rss.notificationengine.config;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import br.com.rss.notificationengine.core.usecase.ManageProviderUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.providers.seed-defaults", havingValue = "true")
public class LocalProviderSeedRunner implements ApplicationRunner {

    private final ProviderConfigRepositoryPort repositoryPort;
    private final ManageProviderUseCase manageProviderUseCase;
    private final NotificationProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (repositoryPort.count() > 0) {
            log.info("Provedores já existentes no MongoDB. Seed inicial ignorado.");
            return;
        }

        NotificationProperties.ProviderSeedProperties seed = properties.getProviders();
        List<ProviderConfig> defaults = List.of(
                ProviderConfig.builder()
                        .code("smtp-mailpit")
                        .name("SMTP Local (Mailpit)")
                        .channel(NotificationChannel.EMAIL)
                        .type(ProviderType.SMTP)
                        .enabled(true)
                        .priority(10)
                        .description("Servidor SMTP local Mailpit para desenvolvimento e testes.")
                        .settings(Map.of(
                                "host", seed.getSmtpHost(),
                                "port", String.valueOf(seed.getSmtpPort()),
                                "from", seed.getSmtpFrom(),
                                "auth", "false",
                                "starttls", "false",
                                "ssl", "false"
                        ))
                        .build(),
                ProviderConfig.builder()
                        .code("ntfy-local")
                        .name("ntfy Push (Open-Source)")
                        .channel(NotificationChannel.PUSH)
                        .type(ProviderType.NTFY)
                        .enabled(true)
                        .priority(10)
                        .description("Servidor push open-source (Docker local ou https://ntfy.sh).")
                        .settings(Map.of(
                                "baseUrl", seed.getNtfyBaseUrl(),
                                "defaultPriority", "default"
                        ))
                        .build(),
                ProviderConfig.builder()
                        .code("whatsapp-mock")
                        .name("Mock WhatsApp (Local)")
                        .channel(NotificationChannel.WHATSAPP)
                        .type(ProviderType.MOCK)
                        .enabled(true)
                        .priority(99)
                        .description("Simulador local de WhatsApp para desenvolvimento sem credenciais externas.")
                        .settings(Map.of())
                        .build(),
                ProviderConfig.builder()
                        .code("sms-mock")
                        .name("Mock SMS (Local)")
                        .channel(NotificationChannel.SMS)
                        .type(ProviderType.MOCK)
                        .enabled(true)
                        .priority(99)
                        .description("Simulador local de SMS para desenvolvimento sem custos de operadora.")
                        .settings(Map.of())
                        .build()
        );

        for (ProviderConfig config : defaults) {
            manageProviderUseCase.create(config);
        }
        log.info("Seed inicial concluído: {} provedor(es) cadastrado(s) no MongoDB.", defaults.size());
    }
}
