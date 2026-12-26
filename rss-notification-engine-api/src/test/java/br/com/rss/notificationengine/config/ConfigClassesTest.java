package br.com.rss.notificationengine.config;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import br.com.rss.notificationengine.core.usecase.ManageProviderUseCase;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfigClassesTest {

    @Test
    void shouldCreateRabbitTopologyBeans() {
        RabbitConfig config = new RabbitConfig();
        TopicExchange main = config.notificationExchange();
        TopicExchange retry = config.notificationRetryExchange();
        TopicExchange dlx = config.notificationDeadLetterExchange();

        Queue email = config.emailQueue();
        Queue sms = config.smsQueue();
        Queue wa = config.whatsappQueue();
        Queue push = config.pushQueue();

        Queue emailRetry = config.emailRetryQueue();
        Queue smsRetry = config.smsRetryQueue();
        Queue waRetry = config.whatsappRetryQueue();
        Queue pushRetry = config.pushRetryQueue();

        Queue emailDlq = config.emailDlq();
        Queue smsDlq = config.smsDlq();
        Queue waDlq = config.whatsappDlq();
        Queue pushDlq = config.pushDlq();

        assertThat(config.messageConverter()).isNotNull();
        assertThat(config.emailBinding(email, main).getRoutingKey()).isEqualTo("notification.email.#");
        assertThat(config.smsBinding(sms, main).getRoutingKey()).isEqualTo("notification.sms.#");
        assertThat(config.whatsappBinding(wa, main).getRoutingKey()).isEqualTo("notification.whatsapp.#");
        assertThat(config.pushBinding(push, main).getRoutingKey()).isEqualTo("notification.push.#");

        assertThat(config.emailRetryBinding(emailRetry, retry).getRoutingKey())
                .isEqualTo("notification.retry.email.#");
        assertThat(config.smsRetryBinding(smsRetry, retry).getRoutingKey())
                .isEqualTo("notification.retry.sms.#");
        assertThat(config.whatsappRetryBinding(waRetry, retry).getRoutingKey())
                .isEqualTo("notification.retry.whatsapp.#");
        assertThat(config.pushRetryBinding(pushRetry, retry).getRoutingKey())
                .isEqualTo("notification.retry.push.#");

        assertThat(config.emailDlqBinding(emailDlq, dlx).getRoutingKey()).isEqualTo("notification.dlq.email.#");
        assertThat(config.smsDlqBinding(smsDlq, dlx).getRoutingKey()).isEqualTo("notification.dlq.sms.#");
        assertThat(config.whatsappDlqBinding(waDlq, dlx).getRoutingKey()).isEqualTo("notification.dlq.whatsapp.#");
        assertThat(config.pushDlqBinding(pushDlq, dlx).getRoutingKey()).isEqualTo("notification.dlq.push.#");
    }

    @Test
    void shouldCreateRestClientOpenApiCorsAndBrowserLauncher() {
        RestClientConfig restConfig = new RestClientConfig();
        assertThat(restConfig.notificationRestClient()).isNotNull();

        OpenApiConfig openApiConfig = new OpenApiConfig();
        assertThat(openApiConfig.notificationEngineOpenApi().getInfo().getTitle())
                .isEqualTo("RSS Notification Engine API");

        NotificationProperties props = new NotificationProperties();
        CorsConfig corsConfig = new CorsConfig(props);
        assertThatCode(() -> corsConfig.addCorsMappings(new CorsRegistry())).doesNotThrowAnyException();
        assertThat(new MongoConfig()).isNotNull();

        props.getBrowser().setOpenOnStartup(false);
        BrowserLauncher launcher = new BrowserLauncher(props);
        assertThatCode(launcher::openSwaggerOnStartup).doesNotThrowAnyException();
        assertThat(launcher.buildNativeOpenCommand("Windows 11", "http://localhost:8080/swagger-ui/index.html"))
                .containsExactly("rundll32", "url.dll,FileProtocolHandler",
                        "http://localhost:8080/swagger-ui/index.html");
        assertThat(launcher.buildNativeOpenCommand("Mac OS X", "http://localhost:8080/swagger-ui/index.html"))
                .containsExactly("open", "http://localhost:8080/swagger-ui/index.html");
        assertThat(launcher.buildNativeOpenCommand("Linux", "http://localhost:8080/swagger-ui/index.html"))
                .containsExactly("xdg-open", "http://localhost:8080/swagger-ui/index.html");
        assertThat(launcher.buildNativeOpenCommand("UnknownOS", "http://localhost:8080/swagger-ui/index.html"))
                .isEmpty();

        String previousHeadless = System.getProperty("java.awt.headless");
        String previousOs = System.getProperty("os.name");
        try {
            System.setProperty("java.awt.headless", "true");
            System.setProperty("os.name", "UnknownOS");
            props.getBrowser().setOpenOnStartup(true);
            assertThatCode(launcher::openSwaggerOnStartup).doesNotThrowAnyException();
        } finally {
            if (previousHeadless == null) {
                System.clearProperty("java.awt.headless");
            } else {
                System.setProperty("java.awt.headless", previousHeadless);
            }
            if (previousOs != null) {
                System.setProperty("os.name", previousOs);
            }
        }
    }

    @Test
    void shouldSeedDefaultLocalProvidersOnlyWhenCollectionIsEmpty() {
        ProviderConfigRepositoryPort repo = mock(ProviderConfigRepositoryPort.class);
        ManageProviderUseCase manageProviderUseCase = mock(ManageProviderUseCase.class);
        NotificationProperties props = new NotificationProperties();
        props.getProviders().setSmtpHost("mailpit");
        props.getProviders().setSmtpPort(1025);
        props.getProviders().setSmtpFrom("no-reply@rss.local");
        props.getProviders().setNtfyBaseUrl("http://ntfy:80");

        LocalProviderSeedRunner runner = new LocalProviderSeedRunner(repo, manageProviderUseCase, props);

        when(repo.count()).thenReturn(0L);
        runner.run(new DefaultApplicationArguments());

        ArgumentCaptor<ProviderConfig> captor = ArgumentCaptor.forClass(ProviderConfig.class);
        verify(manageProviderUseCase, times(4)).create(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(ProviderConfig::getCode)
                .containsExactly("smtp-mailpit", "ntfy-local", "whatsapp-mock", "sms-mock");
        assertThat(captor.getAllValues().getFirst().getSettings())
                .containsEntry("host", "mailpit")
                .containsEntry("port", "1025")
                .containsEntry("from", "no-reply@rss.local");
    }

    @Test
    void shouldSkipSeedWhenProvidersAlreadyExistInDatabase() {
        ProviderConfigRepositoryPort repo = mock(ProviderConfigRepositoryPort.class);
        ManageProviderUseCase manageProviderUseCase = mock(ManageProviderUseCase.class);
        NotificationProperties props = new NotificationProperties();
        LocalProviderSeedRunner runner = new LocalProviderSeedRunner(repo, manageProviderUseCase, props);

        when(repo.count()).thenReturn(2L);
        runner.run(new DefaultApplicationArguments());

        verify(manageProviderUseCase, never()).create(any());
    }

    @Test
    void shouldSeedDemoSmsMockOnlyWhenNoSmsProviderExists() {
        ProviderConfigRepositoryPort repo = mock(ProviderConfigRepositoryPort.class);
        DemoSmsMockSeedRunner runner = new DemoSmsMockSeedRunner(repo);

        when(repo.findByChannel(NotificationChannel.SMS)).thenReturn(List.of());
        runner.run(new DefaultApplicationArguments());

        ArgumentCaptor<ProviderConfig> captor = ArgumentCaptor.forClass(ProviderConfig.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo("sms-mock");
        assertThat(captor.getValue().getChannel()).isEqualTo(NotificationChannel.SMS);
        assertThat(captor.getValue().getType()).isEqualTo(ProviderType.MOCK);
        assertThat(captor.getValue().isEnabled()).isTrue();

        ProviderConfigRepositoryPort repoWithSms = mock(ProviderConfigRepositoryPort.class);
        DemoSmsMockSeedRunner runnerWithExisting = new DemoSmsMockSeedRunner(repoWithSms);
        when(repoWithSms.findByChannel(NotificationChannel.SMS)).thenReturn(List.of(captor.getValue()));
        runnerWithExisting.run(new DefaultApplicationArguments());
        verify(repoWithSms, never()).save(any());
    }
}
