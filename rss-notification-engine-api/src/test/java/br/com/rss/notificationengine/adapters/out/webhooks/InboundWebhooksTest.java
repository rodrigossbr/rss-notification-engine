package br.com.rss.notificationengine.adapters.out.webhooks;

import br.com.rss.notificationengine.adapters.in.rest.controllers.WebhookController;
import br.com.rss.notificationengine.adapters.in.rest.handlers.GlobalExceptionHandler;
import br.com.rss.notificationengine.core.domain.InboundWebhookEvent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.WebhookProcessResult;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.WebhookAuthenticationException;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.usecase.ManageProviderUseCase;
import br.com.rss.notificationengine.core.usecase.ProcessInboundWebhookUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InboundWebhooksTest {

    @Mock
    private ManageProviderUseCase manageProviderUseCase;
    @Mock
    private NotificationLogRepositoryPort logRepositoryPort;

    private WebhookParserRegistry registry;
    private ProcessInboundWebhookUseCase useCase;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        registry = new WebhookParserRegistry(List.of(
                new MetaWhatsAppWebhookParser(),
                new ResendWebhookParser(),
                new TwilioWebhookParser(),
                new EvolutionApiWebhookParser(),
                new GenericWebhookParser()
        ));
        useCase = new ProcessInboundWebhookUseCase(manageProviderUseCase, registry, logRepositoryPort);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new WebhookController(useCase))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldVerifyMetaChallengeAndParseSignedStatusEvents() throws Exception {
        String secret = "meta-app-secret";
        ProviderConfig config = ProviderConfig.builder()
                .code("meta-wa")
                .channel(NotificationChannel.WHATSAPP)
                .type(ProviderType.META_WHATSAPP)
                .settings(Map.of("webhookVerifyToken", "my-verify-token", "webhookSecret", secret))
                .build();
        when(manageProviderUseCase.findByCode("meta-wa")).thenReturn(config);

        mockMvc.perform(get("/v1/webhooks/meta-wa")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "my-verify-token")
                        .param("hub.challenge", "challenge-123"))
                .andExpect(status().isOk())
                .andExpect(content().string("challenge-123"));

        mockMvc.perform(get("/v1/webhooks/meta-wa")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "wrong-token")
                        .param("hub.challenge", "challenge-123"))
                .andExpect(status().isUnauthorized());

        String body = """
                {
                  "entry": [{
                    "changes": [{
                      "value": {
                        "statuses": [
                          {"id": "wamid.1", "status": "delivered", "timestamp": "1735000000"},
                          {"id": "wamid.2", "status": "failed", "errors": [{"code": "131047", "title": "Expired"}]}
                        ]
                      }
                    }]
                  }]
                }
                """;
        String sig = "sha256=" + hmacHex("HmacSHA256", secret.getBytes(StandardCharsets.UTF_8), body);

        NotificationLog existing = NotificationLog.builder()
                .id(UUID.randomUUID())
                .providerMessageId("wamid.1")
                .status(NotificationStatus.SENT)
                .build();
        when(logRepositoryPort.findByProviderMessageId("wamid.1")).thenReturn(Optional.of(existing));
        when(logRepositoryPort.findByProviderMessageId("wamid.2")).thenReturn(Optional.empty());
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/v1/webhooks/meta-wa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", sig)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventsReceived").value(2))
                .andExpect(jsonPath("$.logsUpdated").value(1))
                .andExpect(jsonPath("$.eventsIgnored").value(1));

        verify(logRepositoryPort).save(any(NotificationLog.class));
    }

    @Test
    void shouldVerifyResendSvixSignatureAndHandleBouncedAndNonRegression() throws Exception {
        byte[] rawKey = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        String whsec = "whsec_" + Base64.getEncoder().encodeToString(rawKey);
        ProviderConfig config = ProviderConfig.builder()
                .code("resend-prod")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .settings(Map.of("webhookSecret", whsec))
                .build();
        when(manageProviderUseCase.findByCode("resend-prod")).thenReturn(config);

        String body = """
                {
                  "type": "email.bounced",
                  "created_at": "2026-12-24T12:00:00Z",
                  "data": {
                    "email_id": "re_123",
                    "bounce": {"message": "Mailbox not found"}
                  }
                }
                """;
        String svixId = "msg_1";
        String svixTs = "1735000000";
        String svixSig = "v1," + hmacBase64("HmacSHA256", rawKey, svixId + "." + svixTs + "." + body);

        NotificationLog existing = NotificationLog.builder()
                .id(UUID.randomUUID())
                .providerMessageId("re_123")
                .status(NotificationStatus.SENT)
                .build();
        when(logRepositoryPort.findByProviderMessageId("re_123")).thenReturn(Optional.of(existing));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> {
            NotificationLog saved = inv.getArgument(0);
            assertThat(saved.status()).isEqualTo(NotificationStatus.BOUNCED);
            assertThat(saved.lastError()).isEqualTo("Mailbox not found");
            assertThat(saved.webhookEvents()).hasSize(1);
            return saved;
        });

        WebhookProcessResult res = useCase.process(
                "resend-prod",
                "https://api.example.com/v1/webhooks/resend-prod",
                Map.of("svix-id", svixId, "svix-timestamp", svixTs, "svix-signature", svixSig),
                Map.of(),
                body
        );
        assertThat(res.logsUpdated()).isEqualTo(1);

        assertThatThrownBy(() -> useCase.process(
                "resend-prod",
                "https://api.example.com/v1/webhooks/resend-prod",
                Map.of("svix-id", svixId, "svix-timestamp", svixTs, "svix-signature", "v1,bad"),
                Map.of(),
                body
        )).isInstanceOf(WebhookAuthenticationException.class);
    }

    @Test
    void shouldVerifyTwilioFormCallbackSignatureAndUpdateStatus() throws Exception {
        String authToken = "twilio-secret-token";
        String callbackUrl = "https://api.example.com/v1/webhooks/twilio-sms";
        ProviderConfig config = ProviderConfig.builder()
                .code("twilio-sms")
                .channel(NotificationChannel.SMS)
                .type(ProviderType.TWILIO)
                .settings(Map.of("authToken", authToken, "statusCallbackUrl", callbackUrl))
                .build();
        when(manageProviderUseCase.findByCode("twilio-sms")).thenReturn(config);

        String signature = hmacBase64(
                "HmacSHA1",
                authToken.getBytes(StandardCharsets.UTF_8),
                callbackUrl + "MessageSidSM999MessageStatusdelivered"
        );

        NotificationLog log = NotificationLog.builder()
                .id(UUID.randomUUID())
                .providerMessageId("SM999")
                .status(NotificationStatus.SENT)
                .build();
        when(logRepositoryPort.findByProviderMessageId("SM999")).thenReturn(Optional.of(log));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> {
            NotificationLog saved = inv.getArgument(0);
            assertThat(saved.status()).isEqualTo(NotificationStatus.DELIVERED);
            assertThat(saved.deliveredAt()).isNotNull();
            return saved;
        });

        mockMvc.perform(post("/v1/webhooks/twilio-sms")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .header("X-Twilio-Signature", signature)
                        .content("MessageSid=SM999&MessageStatus=delivered"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logsUpdated").value(1));
    }

    @Test
    void shouldParseEvolutionApiAndGenericWebhooksAndRejectUnsupportedProvider() {
        EvolutionApiWebhookParser evoParser = new EvolutionApiWebhookParser();
        ProviderConfig evoConfig = ProviderConfig.builder()
                .code("evo-1")
                .type(ProviderType.EVOLUTION_API)
                .settings(Map.of("webhookSecret", "evo-sec"))
                .build();
        List<InboundWebhookEvent> evoEvents = evoParser.verifyAndParse(
                evoConfig,
                "",
                Map.of("apikey", "evo-sec"),
                Map.of(),
                "{\"event\":\"messages.update\",\"data\":{\"key\":{\"id\":\"evo-msg-1\"},\"status\":\"READ\"}}"
        );
        assertThat(evoEvents).hasSize(1);
        assertThat(evoEvents.getFirst().mappedStatus()).isEqualTo(NotificationStatus.READ);

        GenericWebhookParser genericParser = new GenericWebhookParser();
        ProviderConfig genericConfig = ProviderConfig.builder()
                .code("wh-1")
                .type(ProviderType.WEBHOOK)
                .settings(Map.of("webhookSecret", "top-secret"))
                .build();
        List<InboundWebhookEvent> genericEvents = genericParser.verifyAndParse(
                genericConfig,
                "",
                Map.of("x-webhook-secret", "top-secret"),
                Map.of(),
                "{\"events\":[{\"providerMessageId\":\"m1\",\"status\":\"DELIVERED\",\"detail\":\"ok\"}]}"
        );
        assertThat(genericEvents).hasSize(1);
        assertThat(genericEvents.getFirst().providerMessageId()).isEqualTo("m1");

        assertThatThrownBy(() -> registry.getRequired(ProviderType.SMTP))
                .isInstanceOf(BusinessException.class);
    }

    private String hmacHex(String algorithm, byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance(algorithm);
        mac.init(new SecretKeySpec(key, algorithm));
        return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }

    private String hmacBase64(String algorithm, byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance(algorithm);
        mac.init(new SecretKeySpec(key, algorithm));
        return Base64.getEncoder().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
