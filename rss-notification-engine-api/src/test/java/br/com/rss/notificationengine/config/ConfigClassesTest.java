package br.com.rss.notificationengine.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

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
        assertThat(restConfig.notificationRestClient(RestClient.builder())).isNotNull();

        OpenApiConfig openApiConfig = new OpenApiConfig();
        assertThat(openApiConfig.notificationEngineOpenApi().getInfo().getTitle())
                .isEqualTo("RSS Notification Engine API");

        NotificationProperties props = new NotificationProperties();
        CorsConfig corsConfig = new CorsConfig(props);
        assertThatCode(() -> corsConfig.addCorsMappings(new CorsRegistry())).doesNotThrowAnyException();

        props.getBrowser().setOpenOnStartup(false);
        BrowserLauncher launcher = new BrowserLauncher(props);
        assertThatCode(launcher::openSwaggerOnStartup).doesNotThrowAnyException();
    }
}
