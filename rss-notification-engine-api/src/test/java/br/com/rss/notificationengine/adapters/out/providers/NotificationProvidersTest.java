package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NotificationProvidersTest {

    private MockRestServiceServer mockServer;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.build();
    }

    @Test
    void shouldResolveStrategiesFromRegistry() {
        MockNotificationProviderAdapter mockAdapter = new MockNotificationProviderAdapter();
        ProviderStrategyRegistry registry = new ProviderStrategyRegistry(List.of(mockAdapter));

        assertThat(registry.getStrategy(ProviderType.MOCK)).isSameAs(mockAdapter);
        assertThatThrownBy(() -> registry.getStrategy(ProviderType.TWILIO))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void shouldSendViaMockProviderAndSimulateFailures() {
        MockNotificationProviderAdapter adapter = new MockNotificationProviderAdapter();
        NotificationLog log = sampleLog(NotificationChannel.EMAIL, "u@e.com");

        ProviderConfig okConfig = ProviderConfig.builder()
                .code("mock-1").type(ProviderType.MOCK).settings(Map.of()).build();
        NotificationDispatchResult result = adapter.send(log, okConfig);
        assertThat(result.providerMessageId()).startsWith("mock-");

        ProviderConfig failConfig = ProviderConfig.builder()
                .code("mock-fail").type(ProviderType.MOCK)
                .settings(Map.of("simulateFailure", "true", "simulateRetryable", "false")).build();
        assertThatThrownBy(() -> adapter.send(log, failConfig))
                .isInstanceOf(ProviderDeliveryException.class)
                .extracting(e -> ((ProviderDeliveryException) e).isRetryable())
                .isEqualTo(false);
    }

    @Test
    void shouldSendViaSmtpProviderAndBuildJavaMailSender() {
        SmtpMailSenderFactory factory = new SmtpMailSenderFactory();
        ProviderConfig cfg = ProviderConfig.builder()
                .code("smtp-1")
                .type(ProviderType.SMTP)
                .settings(Map.of(
                        "host", "localhost",
                        "port", "1025",
                        "username", "user",
                        "password", "pass",
                        "from", "no-reply@rss.dev",
                        "auth", "true",
                        "starttls", "true",
                        "ssl", "false"
                ))
                .build();

        JavaMailSenderImpl created = (JavaMailSenderImpl) factory.create(cfg);
        assertThat(created.getHost()).isEqualTo("localhost");
        assertThat(created.getPort()).isEqualTo(1025);
        assertThat(created.getUsername()).isEqualTo("user");

        SmtpMailSenderFactory mockFactory = mock(SmtpMailSenderFactory.class);
        JavaMailSender mockSender = mock(JavaMailSender.class);
        MimeMessage mime = new MimeMessage(Session.getInstance(new Properties()));
        when(mockFactory.create(cfg)).thenReturn(mockSender);
        when(mockSender.createMimeMessage()).thenReturn(mime);

        SmtpEmailProviderAdapter adapter = new SmtpEmailProviderAdapter(mockFactory);
        assertThat(adapter.getType()).isEqualTo(ProviderType.SMTP);

        NotificationLog emailWithAttachment = sampleLog(NotificationChannel.EMAIL, "a@b.com").toBuilder()
                .content(NotificationContent.builder()
                        .subject("Subj")
                        .body("<b>Oi</b>")
                        .html(true)
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("file.txt")
                                .contentType("text/plain")
                                .contentBase64(Base64.getEncoder().encodeToString("hello".getBytes()))
                                .build()))
                        .build())
                .build();

        NotificationDispatchResult result = adapter.send(emailWithAttachment, cfg);
        assertThat(result.providerType()).isEqualTo(ProviderType.SMTP);
        verify(mockSender).send(mime);

        doThrow(new RuntimeException("SMTP offline")).when(mockSender).send(any(MimeMessage.class));
        assertThatThrownBy(() -> adapter.send(emailWithAttachment, cfg))
                .isInstanceOf(ProviderDeliveryException.class);
    }

    @Test
    void shouldSendViaResendAndHandleHttpErrors() {
        ResendEmailProviderAdapter adapter = new ResendEmailProviderAdapter(restClient);
        assertThat(adapter.getType()).isEqualTo(ProviderType.RESEND);
        ProviderConfig cfg = ProviderConfig.builder()
                .code("resend-1")
                .type(ProviderType.RESEND)
                .settings(Map.of("baseUrl", "https://api.resend.com", "apiKey", "re_123", "from", "hi@rss.dev"))
                .build();

        mockServer.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer re_123"))
                .andRespond(withSuccess("{\"id\":\"email_42\"}", MediaType.APPLICATION_JSON));

        NotificationLog email = sampleLog(NotificationChannel.EMAIL, "dest@rss.dev").toBuilder()
                .content(NotificationContent.builder()
                        .subject("Oi")
                        .body("<p>HTML</p>")
                        .html(true)
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("a.txt").contentBase64("YWJj").build()))
                        .build())
                .build();

        NotificationDispatchResult res = adapter.send(email, cfg);
        assertThat(res.providerMessageId()).isEqualTo("email_42");
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo("https://api.resend.com/emails"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("bad"));
        assertThatThrownBy(() -> adapter.send(sampleLog(NotificationChannel.EMAIL, "d@e.com"), cfg))
                .isInstanceOf(ProviderDeliveryException.class)
                .extracting(e -> ((ProviderDeliveryException) e).isRetryable())
                .isEqualTo(false);
    }

    @Test
    void shouldSendViaNtfyAndHandleHttpErrors() {
        NtfyPushProviderAdapter adapter = new NtfyPushProviderAdapter(restClient);
        assertThat(adapter.getType()).isEqualTo(ProviderType.NTFY);
        ProviderConfig cfg = ProviderConfig.builder()
                .code("ntfy-1")
                .type(ProviderType.NTFY)
                .settings(Map.of("baseUrl", "http://ntfy.local", "accessToken", "tk_1"))
                .build();

        mockServer.expect(requestTo("http://ntfy.local/alerts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer tk_1"))
                .andExpect(header("Tags", "warning"))
                .andRespond(withSuccess("{\"id\":\"ntfy_1\"}", MediaType.APPLICATION_JSON));

        NotificationLog push = sampleLog(NotificationChannel.PUSH, "alerts").toBuilder()
                .content(NotificationContent.builder()
                        .subject("Alerta")
                        .body("CPU alta")
                        .metadata(Map.of("tags", "warning", "priority", "high"))
                        .build())
                .build();

        assertThat(adapter.send(push, cfg).providerMessageId()).isEqualTo("ntfy_1");
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo("http://ntfy.local/alerts"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> adapter.send(push, cfg))
                .isInstanceOf(ProviderDeliveryException.class)
                .extracting(e -> ((ProviderDeliveryException) e).isRetryable())
                .isEqualTo(true);
    }

    @Test
    void shouldSendViaFcmAndHandleHttpErrors() {
        FcmPushProviderAdapter adapter = new FcmPushProviderAdapter(restClient);
        assertThat(adapter.getType()).isEqualTo(ProviderType.FCM);
        ProviderConfig cfg = ProviderConfig.builder()
                .code("fcm-1")
                .type(ProviderType.FCM)
                .settings(Map.of("projectId", "proj-1", "accessToken", "oauth_tok"))
                .build();

        mockServer.expect(requestTo("https://fcm.googleapis.com/v1/projects/proj-1/messages:send"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"name\":\"projects/proj-1/messages/99\"}", MediaType.APPLICATION_JSON));

        NotificationLog push = sampleLog(NotificationChannel.PUSH, "device-token").toBuilder()
                .content(NotificationContent.builder()
                        .subject("Push")
                        .body("Msg")
                        .metadata(Map.of("screen", "home"))
                        .build())
                .build();

        assertThat(adapter.send(push, cfg).providerMessageId()).isEqualTo("projects/proj-1/messages/99");
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo("https://fcm.googleapis.com/v1/projects/proj-1/messages:send"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> adapter.send(push, cfg))
                .isInstanceOf(ProviderDeliveryException.class)
                .extracting(e -> ((ProviderDeliveryException) e).isRetryable())
                .isEqualTo(true);
    }

    @Test
    void shouldSendViaMetaWhatsAppAndEvolutionApi() {
        MetaWhatsAppProviderAdapter meta = new MetaWhatsAppProviderAdapter(restClient);
        assertThat(meta.getType()).isEqualTo(ProviderType.META_WHATSAPP);
        ProviderConfig metaCfg = ProviderConfig.builder()
                .code("meta-wa")
                .type(ProviderType.META_WHATSAPP)
                .settings(Map.of("phoneNumberId", "12345", "accessToken", "wa_tok"))
                .build();

        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/messages"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.123\"}]}", MediaType.APPLICATION_JSON));

        NotificationLog wa = sampleLog(NotificationChannel.WHATSAPP, "+5551999999999");
        assertThat(meta.send(wa, metaCfg).providerMessageId()).isEqualTo("wamid.123");
        mockServer.verify();

        mockServer.reset();
        EvolutionWhatsAppProviderAdapter evo = new EvolutionWhatsAppProviderAdapter(restClient);
        assertThat(evo.getType()).isEqualTo(ProviderType.EVOLUTION_API);
        ProviderConfig evoCfg = ProviderConfig.builder()
                .code("evo-wa")
                .type(ProviderType.EVOLUTION_API)
                .settings(Map.of("baseUrl", "http://evo.local", "instance", "main", "apiKey", "evo_key"))
                .build();

        mockServer.expect(requestTo("http://evo.local/message/sendText/main"))
                .andExpect(header("apikey", "evo_key"))
                .andRespond(withSuccess("{\"key\":{\"id\":\"EVO_77\"}}", MediaType.APPLICATION_JSON));

        assertThat(evo.send(wa, evoCfg).providerMessageId()).isEqualTo("EVO_77");
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo("http://evo.local/message/sendText/main"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> evo.send(wa, evoCfg)).isInstanceOf(ProviderDeliveryException.class);
    }

    @Test
    void shouldSendViaTwilioAndWebhook() {
        TwilioSmsProviderAdapter twilio = new TwilioSmsProviderAdapter(restClient);
        assertThat(twilio.getType()).isEqualTo(ProviderType.TWILIO);
        ProviderConfig twilioCfg = ProviderConfig.builder()
                .code("twilio-1")
                .type(ProviderType.TWILIO)
                .settings(Map.of("accountSid", "AC123", "authToken", "secret", "fromNumber", "+15005550006"))
                .build();

        mockServer.expect(requestTo("https://api.twilio.com/2010-04-01/Accounts/AC123/Messages.json"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"sid\":\"SM999\"}", MediaType.APPLICATION_JSON));

        NotificationLog sms = sampleLog(NotificationChannel.SMS, "+5551999999999");
        assertThat(twilio.send(sms, twilioCfg).providerMessageId()).isEqualTo("SM999");
        mockServer.verify();

        mockServer.reset();
        WebhookNotificationProviderAdapter webhook = new WebhookNotificationProviderAdapter(restClient);
        assertThat(webhook.getType()).isEqualTo(ProviderType.WEBHOOK);
        ProviderConfig whCfg = ProviderConfig.builder()
                .code("wh-1")
                .type(ProviderType.WEBHOOK)
                .settings(Map.of("url", "https://hooks.local/notify", "authHeader", "X-Token", "authValue", "abc"))
                .build();

        mockServer.expect(requestTo("https://hooks.local/notify"))
                .andExpect(header("X-Token", "abc"))
                .andRespond(withSuccess("accepted", MediaType.TEXT_PLAIN));

        assertThat(webhook.send(sms, whCfg).providerMessageId()).startsWith("webhook-");
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo("https://hooks.local/notify"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        assertThatThrownBy(() -> webhook.send(sms, whCfg)).isInstanceOf(ProviderDeliveryException.class);
    }

    private NotificationLog sampleLog(NotificationChannel channel, String destination) {
        return NotificationLog.builder()
                .id(UUID.randomUUID())
                .sendId(UUID.randomUUID())
                .channel(channel)
                .destination(destination)
                .content(NotificationContent.builder().subject("Assunto").body("Corpo").build())
                .build();
    }
}
