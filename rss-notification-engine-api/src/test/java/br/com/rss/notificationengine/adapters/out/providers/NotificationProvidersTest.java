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
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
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

    @Test
    void shouldSendAttachmentsAcrossSupportedProvidersAndRejectInFcm() {
        NotificationAttachment pdf = NotificationAttachment.builder()
                .filename("boleto.pdf")
                .contentType("application/pdf")
                .contentBase64(Base64.getEncoder().encodeToString("pdf-bytes".getBytes()))
                .build();
        NotificationAttachment audio = NotificationAttachment.builder()
                .filename("voz.ogg")
                .contentType("audio/ogg")
                .contentBase64(Base64.getEncoder().encodeToString("ogg-bytes".getBytes()))
                .build();

        MetaWhatsAppProviderAdapter meta = new MetaWhatsAppProviderAdapter(restClient);
        ProviderConfig metaCfg = ProviderConfig.builder()
                .code("meta-wa")
                .type(ProviderType.META_WHATSAPP)
                .settings(Map.of("phoneNumberId", "12345", "accessToken", "wa_tok"))
                .build();

        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/media"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer wa_tok"))
                .andRespond(withSuccess("{\"id\":\"media_99\"}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.type").value("document"))
                .andExpect(jsonPath("$.document.id").value("media_99"))
                .andExpect(jsonPath("$.document.filename").value("boleto.pdf"))
                .andExpect(jsonPath("$.document.caption").value("Segue o boleto"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.doc1\"}]}", MediaType.APPLICATION_JSON));

        NotificationLog waWithPdf = sampleLog(NotificationChannel.WHATSAPP, "+5551999999999").toBuilder()
                .content(NotificationContent.builder()
                        .body("Segue o boleto")
                        .attachments(List.of(pdf))
                        .build())
                .build();
        assertThat(meta.send(waWithPdf, metaCfg).providerMessageId()).isEqualTo("wamid.doc1");
        mockServer.verify();

        mockServer.reset();
        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/messages"))
                .andExpect(jsonPath("$.type").value("text"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.txt1\"}]}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/media"))
                .andRespond(withSuccess("{\"id\":\"media_audio\"}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/messages"))
                .andExpect(jsonPath("$.type").value("audio"))
                .andExpect(jsonPath("$.audio.id").value("media_audio"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.aud1\"}]}", MediaType.APPLICATION_JSON));

        NotificationLog waWithAudio = sampleLog(NotificationChannel.WHATSAPP, "+5551999999999").toBuilder()
                .content(NotificationContent.builder().body("Ouça").attachments(List.of(audio)).build())
                .build();
        assertThat(meta.send(waWithAudio, metaCfg).providerMessageId()).isEqualTo("wamid.txt1");
        mockServer.verify();

        mockServer.reset();
        EvolutionWhatsAppProviderAdapter evo = new EvolutionWhatsAppProviderAdapter(restClient);
        ProviderConfig evoCfg = ProviderConfig.builder()
                .code("evo-wa")
                .type(ProviderType.EVOLUTION_API)
                .settings(Map.of("baseUrl", "http://evo.local", "instance", "main", "apiKey", "evo_key"))
                .build();
        mockServer.expect(requestTo("http://evo.local/message/sendMedia/main"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.mediatype").value("document"))
                .andExpect(jsonPath("$.fileName").value("boleto.pdf"))
                .andRespond(withSuccess("{\"key\":{\"id\":\"EVO_DOC\"}}", MediaType.APPLICATION_JSON));
        assertThat(evo.send(waWithPdf, evoCfg).providerMessageId()).isEqualTo("EVO_DOC");
        mockServer.verify();

        mockServer.reset();
        NtfyPushProviderAdapter ntfy = new NtfyPushProviderAdapter(restClient);
        ProviderConfig ntfyCfg = ProviderConfig.builder()
                .code("ntfy-1")
                .type(ProviderType.NTFY)
                .settings(Map.of("baseUrl", "http://ntfy.local"))
                .build();
        mockServer.expect(requestTo("http://ntfy.local/alerts"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("Filename", "boleto.pdf"))
                .andExpect(header("Message", "Novo documento"))
                .andExpect(content().bytes("pdf-bytes".getBytes()))
                .andRespond(withSuccess("{\"id\":\"ntfy_att\"}", MediaType.APPLICATION_JSON));
        NotificationLog pushWithPdf = sampleLog(NotificationChannel.PUSH, "alerts").toBuilder()
                .content(NotificationContent.builder()
                        .subject("Documento")
                        .body("Novo documento")
                        .attachments(List.of(pdf))
                        .build())
                .build();
        assertThat(ntfy.send(pushWithPdf, ntfyCfg).providerMessageId()).isEqualTo("ntfy_att");
        mockServer.verify();

        FcmPushProviderAdapter fcm = new FcmPushProviderAdapter(restClient);
        ProviderConfig fcmCfg = ProviderConfig.builder()
                .code("fcm-1")
                .type(ProviderType.FCM)
                .settings(Map.of("projectId", "proj-1", "accessToken", "oauth_tok"))
                .build();
        assertThatThrownBy(() -> fcm.send(pushWithPdf, fcmCfg))
                .isInstanceOf(ProviderDeliveryException.class)
                .extracting(e -> ((ProviderDeliveryException) e).isRetryable())
                .isEqualTo(false);

        mockServer.reset();
        WebhookNotificationProviderAdapter webhook = new WebhookNotificationProviderAdapter(restClient);
        ProviderConfig whCfg = ProviderConfig.builder()
                .code("wh-1")
                .type(ProviderType.WEBHOOK)
                .settings(Map.of("url", "https://hooks.local/notify"))
                .build();
        mockServer.expect(requestTo("https://hooks.local/notify"))
                .andExpect(jsonPath("$.attachments[0].filename").value("boleto.pdf"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));
        assertThat(webhook.send(waWithPdf, whCfg).providerMessageId()).startsWith("webhook-");
        mockServer.verify();

        MockNotificationProviderAdapter mockAdapter = new MockNotificationProviderAdapter();
        ProviderConfig mockCfg = ProviderConfig.builder()
                .code("mock-1").type(ProviderType.MOCK).settings(Map.of()).build();
        assertThat(mockAdapter.send(waWithPdf, mockCfg).rawResponse()).contains("1 attachment(s)");

        // AttachmentMediaHelper branches
        assertThat(AttachmentMediaHelper.resolveContentType(NotificationAttachment.builder()
                .filename("file.unknownext").contentBase64("YWJj").build()))
                .isEqualTo("application/octet-stream");
        assertThat(AttachmentMediaHelper.classifyMediaType("image/png")).isEqualTo("image");
        assertThat(AttachmentMediaHelper.classifyMediaType("video/mp4")).isEqualTo("video");
        assertThat(AttachmentMediaHelper.classifyMediaType("audio/ogg")).isEqualTo("audio");
        assertThat(AttachmentMediaHelper.sanitizeHeaderValue(null)).isEmpty();

        // Missing media id in Meta WhatsApp upload + HTTP error + generic network error
        mockServer.reset();
        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/media"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> meta.send(waWithPdf, metaCfg))
                .isInstanceOf(ProviderDeliveryException.class);

        mockServer.reset();
        mockServer.expect(requestTo("https://graph.facebook.com/v22.0/12345/messages"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> meta.send(sampleLog(NotificationChannel.WHATSAPP, "+5551999999999"), metaCfg))
                .isInstanceOf(ProviderDeliveryException.class)
                .extracting(e -> ((ProviderDeliveryException) e).isRetryable())
                .isEqualTo(true);

        // Twilio with statusCallbackUrl and error branches
        TwilioSmsProviderAdapter twilio = new TwilioSmsProviderAdapter(restClient);
        ProviderConfig twilioCbCfg = ProviderConfig.builder()
                .code("twilio-cb")
                .type(ProviderType.TWILIO)
                .settings(Map.of(
                        "accountSid", "AC123",
                        "authToken", "secret",
                        "fromNumber", "+15005550006",
                        "statusCallbackUrl", "https://api.example.com/v1/webhooks/twilio-cb"
                ))
                .build();
        mockServer.reset();
        mockServer.expect(requestTo("https://api.twilio.com/2010-04-01/Accounts/AC123/Messages.json"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> twilio.send(sampleLog(NotificationChannel.SMS, "+5551999999999"), twilioCbCfg))
                .isInstanceOf(ProviderDeliveryException.class);

        // Generic runtime/network errors across RestClient adapters
        RestClient failingClient = mock(RestClient.class);
        when(failingClient.post()).thenThrow(new RuntimeException("network timeout"));
        when(failingClient.put()).thenThrow(new RuntimeException("network timeout"));

        assertThatThrownBy(() -> new ResendEmailProviderAdapter(failingClient)
                .send(sampleLog(NotificationChannel.EMAIL, "a@b.com"),
                        ProviderConfig.builder().code("r").type(ProviderType.RESEND)
                                .settings(Map.of("apiKey", "k", "from", "f@b.com")).build()))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> new MetaWhatsAppProviderAdapter(failingClient)
                .send(sampleLog(NotificationChannel.WHATSAPP, "+5551999999999"), metaCfg))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> new EvolutionWhatsAppProviderAdapter(failingClient)
                .send(sampleLog(NotificationChannel.WHATSAPP, "+5551999999999"), evoCfg))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> new NtfyPushProviderAdapter(failingClient)
                .send(pushWithPdf, ntfyCfg))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> new FcmPushProviderAdapter(failingClient)
                .send(sampleLog(NotificationChannel.PUSH, "tok"), fcmCfg))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> new TwilioSmsProviderAdapter(failingClient)
                .send(sampleLog(NotificationChannel.SMS, "+5551999999999"), twilioCbCfg))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> new WebhookNotificationProviderAdapter(failingClient)
                .send(sampleLog(NotificationChannel.EMAIL, "a@b.com"), whCfg))
                .isInstanceOf(ProviderDeliveryException.class);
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
