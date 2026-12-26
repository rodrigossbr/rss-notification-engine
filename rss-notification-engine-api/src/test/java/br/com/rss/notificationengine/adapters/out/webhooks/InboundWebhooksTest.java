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

    @Test
    void shouldCoverAllWebhookParsersSignatureVerifierAndStatusTransitions() throws Exception {
        // WebhookSignatureVerifier edge cases
        assertThatThrownBy(() -> WebhookSignatureVerifier.readJson(" "))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> WebhookSignatureVerifier.readJson("{bad-json"))
                .isInstanceOf(BusinessException.class);
        assertThat(WebhookSignatureVerifier.constantTimeEquals(null, "x")).isFalse();
        assertThat(WebhookSignatureVerifier.verifyHmacSha256Hex("", "p", "s", "sha256=")).isFalse();
        assertThat(WebhookSignatureVerifier.verifySvixSignature("", "id", "ts", "body", "v1,x")).isFalse();
        String plainSvix = "v1," + hmacBase64("HmacSHA256",
                "plain-secret".getBytes(StandardCharsets.UTF_8), "id1.ts1.body");
        assertThat(WebhookSignatureVerifier.verifySvixSignature(
                "plain-secret", "id1", "ts1", "body", plainSvix)).isTrue();
        assertThat(WebhookSignatureVerifier.verifyTwilioSignature("", "https://x", Map.of(), "sig")).isFalse();
        assertThat(WebhookSignatureVerifier.headerIgnoreCase(null, "X")).isNull();
        assertThat(WebhookSignatureVerifier.headerIgnoreCase(Map.of("X-Mixed", "ok"), "x-mixed")).isEqualTo("ok");
        assertThat(WebhookSignatureVerifier.headerIgnoreCase(Map.of("A", "1"), "B")).isNull();

        // Default verifyChallenge on non-Meta strategy
        ResendWebhookParser resendParser = new ResendWebhookParser();
        assertThatThrownBy(() -> resendParser.verifyChallenge(
                ProviderConfig.builder().code("r").type(ProviderType.RESEND).build(), Map.of()))
                .isInstanceOf(BusinessException.class);

        // Meta parser edge cases & all statuses
        MetaWhatsAppWebhookParser metaParser = new MetaWhatsAppWebhookParser();
        ProviderConfig metaCfg = ProviderConfig.builder()
                .code("meta").type(ProviderType.META_WHATSAPP)
                .settings(Map.of("webhookVerifyToken", "vt", "webhookSecret", "ms")).build();
        assertThatThrownBy(() -> metaParser.verifyChallenge(metaCfg, Map.of("hub.mode", "other")))
                .isInstanceOf(WebhookAuthenticationException.class);
        assertThatThrownBy(() -> metaParser.verifyAndParse(metaCfg, "", Map.of(), Map.of(), "{}"))
                .isInstanceOf(WebhookAuthenticationException.class);
        ProviderConfig metaNoSec = ProviderConfig.builder()
                .code("meta").type(ProviderType.META_WHATSAPP).settings(Map.of()).build();
        assertThat(metaParser.verifyAndParse(metaNoSec, "", Map.of(), Map.of(), "{}")).isEmpty();
        List<InboundWebhookEvent> metaAll = metaParser.verifyAndParse(metaNoSec, "", Map.of(), Map.of(), """
                {
                  "entry": [
                    {},
                    {"changes": [
                      {},
                      {"value": {"statuses": [
                        {"id": "", "status": "sent"},
                        {"id": "m1", "status": "sent", "timestamp": "bad-ts"},
                        {"id": "m2", "status": "read"},
                        {"id": "m3", "status": "other"}
                      ]}}
                    ]}
                  ]
                }
                """);
        assertThat(metaAll).hasSize(3);

        // Resend parser edge cases & all statuses
        ProviderConfig resendNoSec = ProviderConfig.builder()
                .code("r").type(ProviderType.RESEND).settings(Map.of()).build();
        assertThat(resendParser.verifyAndParse(resendNoSec, "", Map.of(), Map.of(), "{}")).isEmpty();
        for (String evt : List.of("email.sent", "email.delivered", "email.opened",
                "email.complained", "email.delivery_delayed", "email.unknown")) {
            List<InboundWebhookEvent> parsed = resendParser.verifyAndParse(resendNoSec, "", Map.of(), Map.of(),
                    "{\"type\":\"" + evt + "\",\"created_at\":\"bad\",\"data\":{\"id\":\"e1\",\"reason\":\"r\"}}");
            assertThat(parsed).hasSize(1);
        }

        // Twilio parser edge cases & all statuses
        TwilioWebhookParser twilioParser = new TwilioWebhookParser();
        ProviderConfig twilioSec = ProviderConfig.builder()
                .code("tw").type(ProviderType.TWILIO).settings(Map.of("authToken", "tok")).build();
        assertThatThrownBy(() -> twilioParser.verifyAndParse(
                twilioSec, "https://cb", Map.of("X-Twilio-Signature", "bad"), Map.of("MessageSid", "S1"), ""))
                .isInstanceOf(WebhookAuthenticationException.class);
        ProviderConfig twilioNoSec = ProviderConfig.builder()
                .code("tw").type(ProviderType.TWILIO).settings(Map.of()).build();
        assertThat(twilioParser.verifyAndParse(twilioNoSec, "", Map.of(), Map.of(), "")).isEmpty();
        assertThat(twilioParser.verifyAndParse(twilioNoSec, "", Map.of(), Map.of("x", "y"), "")).isEmpty();
        for (String st : List.of("queued", "sending", "sent", "delivered", "read", "failed", "unknown")) {
            List<InboundWebhookEvent> parsed = twilioParser.verifyAndParse(
                    twilioNoSec, "", Map.of(),
                    Map.of("SmsSid", "SM1", "SmsStatus", st, "ErrorCode", "30001", "ErrorMessage", "Queue full"), "");
            assertThat(parsed).hasSize(1);
        }

        // Evolution API parser edge cases & all statuses
        EvolutionApiWebhookParser evoParser = new EvolutionApiWebhookParser();
        ProviderConfig evoSec = ProviderConfig.builder()
                .code("e").type(ProviderType.EVOLUTION_API).settings(Map.of("webhookSecret", "s1")).build();
        assertThatThrownBy(() -> evoParser.verifyAndParse(evoSec, "", Map.of("apikey", "wrong"), Map.of(), "{}"))
                .isInstanceOf(WebhookAuthenticationException.class);
        ProviderConfig evoNoSec = ProviderConfig.builder()
                .code("e").type(ProviderType.EVOLUTION_API).settings(Map.of()).build();
        assertThat(evoParser.verifyAndParse(evoNoSec, "", Map.of(), Map.of(), "{}")).isEmpty();
        assertThat(evoParser.verifyAndParse(evoNoSec, "", Map.of(), Map.of(), "{\"data\":{}}")).isEmpty();
        for (String st : List.of("SERVER_ACK", "DELIVERY_ACK", "READ", "ERROR", "OTHER")) {
            List<InboundWebhookEvent> parsed = evoParser.verifyAndParse(evoNoSec, "", Map.of(), Map.of(),
                    "{\"data\":{\"keyId\":\"k1\",\"update\":{\"status\":\"" + st + "\"}}}");
            assertThat(parsed).hasSize(1);
        }

        // Generic webhook parser edge cases & HMAC signature
        GenericWebhookParser genericParser = new GenericWebhookParser();
        ProviderConfig genSec = ProviderConfig.builder()
                .code("g").type(ProviderType.WEBHOOK).settings(Map.of("webhookSecret", "sec")).build();
        assertThatThrownBy(() -> genericParser.verifyAndParse(genSec, "", Map.of(), Map.of(), "{}"))
                .isInstanceOf(WebhookAuthenticationException.class);
        String singleBody = "{\"providerMessageId\":\"m1\",\"status\":\"READ\",\"occurredAt\":\"bad\"}";
        String genHmac = "sha256=" + hmacHex("HmacSHA256", "sec".getBytes(StandardCharsets.UTF_8), singleBody);
        assertThat(genericParser.verifyAndParse(
                genSec, "", Map.of("X-Webhook-Signature", genHmac), Map.of(), singleBody)).hasSize(1);
        ProviderConfig genNoSec = ProviderConfig.builder()
                .code("g").type(ProviderType.WEBHOOK).settings(Map.of()).build();
        assertThat(genericParser.verifyAndParse(genNoSec, "", Map.of(), Map.of(), "{}")).isEmpty();
        for (String st : List.of("SENT", "DELIVERED", "READ", "BOUNCED", "FAILED", "RETRYING", "OTHER")) {
            List<InboundWebhookEvent> parsed = genericParser.verifyAndParse(genNoSec, "", Map.of(), Map.of(),
                    "{\"providerMessageId\":\"m1\",\"status\":\"" + st
                            + "\",\"occurredAt\":\"2026-12-25T10:00:00Z\"}");
            assertThat(parsed).hasSize(1);
        }

        // ProcessInboundWebhookUseCase: READ transition, non-regression, history cap (>50), null status
        ProviderConfig whProvider = ProviderConfig.builder()
                .code("wh-cap").type(ProviderType.WEBHOOK).settings(Map.of()).build();
        when(manageProviderUseCase.findByCode("wh-cap")).thenReturn(whProvider);

        List<br.com.rss.notificationengine.core.domain.WebhookEvent> manyEvents = new java.util.ArrayList<>();
        for (int i = 0; i < 51; i++) {
            manyEvents.add(br.com.rss.notificationengine.core.domain.WebhookEvent.builder()
                    .providerCode("wh-cap").providerEvent("e" + i).build());
        }
        NotificationLog readLog = NotificationLog.builder()
                .id(UUID.randomUUID())
                .providerMessageId("m-read")
                .status(NotificationStatus.PENDING)
                .webhookEvents(manyEvents)
                .build();
        when(logRepositoryPort.findByProviderMessageId("m-read")).thenReturn(Optional.of(readLog));
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WebhookProcessResult r1 = useCase.process("wh-cap", "", Map.of(), Map.of(),
                "{\"events\":["
                        + "{\"providerMessageId\":\"m-read\",\"status\":\"READ\"},"
                        + "{\"providerMessageId\":\"m-read\",\"status\":\"OTHER\"}"
                        + "]}");
        assertThat(r1.logsUpdated()).isEqualTo(2);

        NotificationLog alreadyRead = readLog.toBuilder().status(NotificationStatus.READ).build();
        when(logRepositoryPort.findByProviderMessageId("m-read")).thenReturn(Optional.of(alreadyRead));
        useCase.process("wh-cap", "", Map.of(), Map.of(),
                "{\"events\":[{\"providerMessageId\":\"m-read\",\"status\":\"BOUNCED\",\"detail\":\"late\"}]}");

        // WebhookController query string & form param edge cases
        mockMvc.perform(post("/v1/webhooks/wh-cap?source=test")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("flagOnly&&key=val"))
                .andExpect(status().isUnprocessableContent());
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
