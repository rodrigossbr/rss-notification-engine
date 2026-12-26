package br.com.rss.notificationengine.adapters.in.rest;

import br.com.rss.notificationengine.adapters.in.rest.controllers.NotificationController;
import br.com.rss.notificationengine.adapters.in.rest.controllers.ProviderController;
import br.com.rss.notificationengine.adapters.in.rest.filters.ApiKeyAuthFilter;
import br.com.rss.notificationengine.adapters.in.rest.filters.RequestCorrelationFilter;
import br.com.rss.notificationengine.adapters.in.rest.handlers.GlobalExceptionHandler;
import br.com.rss.notificationengine.adapters.in.rest.response.NotificationLogResponse;
import br.com.rss.notificationengine.adapters.in.rest.response.ProviderCatalogResponse;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.DuplicateResourceException;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.exception.ProviderReadOnlyException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.usecase.ManageProviderUseCase;
import br.com.rss.notificationengine.core.usecase.QueryNotificationLogUseCase;
import br.com.rss.notificationengine.core.usecase.SendNotificationUseCase;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RestControllersTest {

    @Mock
    private SendNotificationUseCase sendUseCase;
    @Mock
    private QueryNotificationLogUseCase queryUseCase;
    @Mock
    private ManageProviderUseCase providerUseCase;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new NotificationController(sendUseCase, queryUseCase),
                        new ProviderController(providerUseCase)
                )
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void shouldHandleNotificationEndpoints() throws Exception {
        UUID id = UUID.randomUUID();
        UUID sendId = UUID.randomUUID();
        NotificationLog saved = NotificationLog.builder()
                .id(id)
                .sendId(sendId)
                .destination("user@rss.dev")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.QUEUED)
                .content(NotificationContent.builder()
                        .subject("Oi")
                        .body("Corpo")
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("comprovante.pdf")
                                .contentType("application/pdf")
                                .contentBase64(Base64.getEncoder()
                                        .encodeToString("pdf".getBytes(StandardCharsets.UTF_8)))
                                .build()))
                        .build())
                .createdAt(Instant.now())
                .build();

        when(sendUseCase.execute(any())).thenReturn(saved);
        when(sendUseCase.executeBatch(any())).thenReturn(List.of(saved));
        when(queryUseCase.findById(id)).thenReturn(saved);
        when(queryUseCase.findBySendId(sendId)).thenReturn(List.of(saved));
        when(queryUseCase.search(any(), any())).thenReturn(new PageImpl<>(List.of(saved), PageRequest.of(0, 20), 1));
        when(queryUseCase.replay(eq(id), any())).thenReturn(saved);
        when(queryUseCase.getStats()).thenReturn(NotificationStats.builder()
                .total(5).byStatus(Map.of("SENT", 5L)).byChannel(Map.of("EMAIL", 5L))
                .byProvider(Map.of("smtp-mailpit", 5L)).sentLast24Hours(5).failedLast24Hours(0).build());

        mockMvc.perform(post("/v1/notifications")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idempotencyKey": "body-idem-1",
                                  "destination": "user@rss.dev",
                                  "channel": "EMAIL",
                                  "content": {
                                    "subject": "Oi",
                                    "body": "Corpo",
                                    "html": false,
                                    "attachments": [
                                      {
                                        "filename": "anexo.txt",
                                        "contentType": "text/plain",
                                        "contentBase64": "YWJj"
                                      }
                                    ]
                                  }
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"));

        mockMvc.perform(post("/v1/notifications/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notifications": [
                                    { "destination": "user@rss.dev", "channel": "EMAIL", "content": { "body": "Oi" } }
                                  ]
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$[0].channel").value("EMAIL"));

        mockMvc.perform(get("/v1/notifications").param("channel", "EMAIL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].destination").value("user@rss.dev"));

        mockMvc.perform(get("/v1/notifications/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.attachmentsCount").value(1))
                .andExpect(jsonPath("$.attachments[0].filename").value("comprovante.pdf"))
                .andExpect(jsonPath("$.attachments[0].sizeBytes").value(3));

        MockMultipartFile filePart = new MockMultipartFile(
                "files",
                "nota.pdf",
                "application/pdf",
                "conteudo-pdf".getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile emptyPart = new MockMultipartFile("files", "", "text/plain", new byte[0]);
        MockMultipartFile namelessPart = new MockMultipartFile("files", " ", null, "x".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/v1/notifications/multipart")
                        .file(filePart)
                        .file(emptyPart)
                        .file(namelessPart)
                        .param("destination", "user@rss.dev")
                        .param("channel", "EMAIL")
                        .param("subject", "Nota Fiscal")
                        .param("body", "Segue em anexo"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"));

        MultipartFile brokenFile = mock(MultipartFile.class);
        when(brokenFile.isEmpty()).thenReturn(false);
        when(brokenFile.getOriginalFilename()).thenReturn("broken.bin");
        when(brokenFile.getBytes()).thenThrow(new IOException("disk fail"));
        NotificationController directController = new NotificationController(sendUseCase, queryUseCase);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> directController.sendMultipart(
                null, "user@rss.dev", NotificationChannel.EMAIL, null, null, "body",
                false, null, null, List.of(brokenFile)))
                .isInstanceOf(BusinessException.class);

        NotificationLog badBase64Log = saved.toBuilder()
                .content(NotificationContent.builder()
                        .body("x")
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("bad.bin").contentBase64("!!!").build()))
                        .build())
                .build();
        assertThat(NotificationLogResponse.fromDomain(badBase64Log).attachments().getFirst().sizeBytes()).isZero();
        assertThat(ProviderCatalogResponse.buildDefault().providersReadOnly()).isFalse();

        mockMvc.perform(get("/v1/notifications/send/" + sendId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sendId").value(sendId.toString()));

        mockMvc.perform(post("/v1/notifications/" + id + "/replay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"overrideProviderCode\":\"resend-email\"}"))
                .andExpect(status().isAccepted());

        mockMvc.perform(get("/v1/notifications/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(5));
    }

    @Test
    void shouldHandleProviderEndpoints() throws Exception {
        ProviderConfig cfg = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("resend-1")
                .name("Resend")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .enabled(true)
                .priority(10)
                .settings(Map.of("apiKey", "re_123456", "from", "hi@rss.dev"))
                .build();

        when(providerUseCase.listEffective(any())).thenReturn(List.of(cfg));
        when(providerUseCase.findByCode("resend-1")).thenReturn(cfg);
        when(providerUseCase.create(any())).thenReturn(cfg);
        when(providerUseCase.update(eq("resend-1"), any())).thenReturn(cfg);
        when(providerUseCase.toggleEnabled("resend-1", false)).thenReturn(cfg.toBuilder().enabled(false).build());
        when(providerUseCase.maskSecrets(any())).thenReturn(Map.of("apiKey", "****3456"));
        when(providerUseCase.testProvider("resend-1", "a@b.com", "Test", "Hi"))
                .thenReturn(NotificationDispatchResult.builder()
                        .providerCode("resend-1")
                        .providerType(ProviderType.RESEND)
                        .providerMessageId("msg-1")
                        .rawResponse("OK")
                        .build());

        when(providerUseCase.isReadOnly()).thenReturn(true);
        mockMvc.perform(get("/v1/providers/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providersReadOnly").value(true))
                .andExpect(jsonPath("$.channels").isArray())
                .andExpect(jsonPath("$.providerTypes").isArray());

        mockMvc.perform(get("/v1/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].settings.apiKey").value("****3456"));

        mockMvc.perform(get("/v1/providers/resend-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("resend-1"));

        mockMvc.perform(post("/v1/providers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "resend-1",
                                  "name": "Resend",
                                  "channel": "EMAIL",
                                  "type": "RESEND",
                                  "settings": { "apiKey": "re_123456", "from": "hi@rss.dev" }
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/v1/providers/resend-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Resend",
                                  "channel": "EMAIL",
                                  "type": "RESEND",
                                  "settings": { "from": "hi@rss.dev" }
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/v1/providers/resend-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/v1/providers/resend-1/test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"destination\":\"a@b.com\",\"subject\":\"Test\",\"message\":\"Hi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providerMessageId").value("msg-1"));

        mockMvc.perform(delete("/v1/providers/resend-1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldTranslateExceptionsToProblemDetail() throws Exception {
        when(providerUseCase.findByCode("404")).thenThrow(new ResourceNotFoundException("Not found"));
        mockMvc.perform(get("/v1/providers/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"));

        when(providerUseCase.findByCode("409")).thenThrow(new DuplicateResourceException("Exists"));
        mockMvc.perform(get("/v1/providers/409"))
                .andExpect(status().isConflict());

        when(providerUseCase.findByCode("422")).thenThrow(new BusinessException("Invalid"));
        mockMvc.perform(get("/v1/providers/422"))
                .andExpect(status().isUnprocessableContent());

        when(providerUseCase.findByCode("403"))
                .thenThrow(new ProviderReadOnlyException("Somente leitura"));
        mockMvc.perform(get("/v1/providers/403"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Provedores em modo somente leitura"));

        when(providerUseCase.findByCode("502"))
                .thenThrow(new ProviderDeliveryException("502", "Down", true));
        mockMvc.perform(get("/v1/providers/502"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.providerCode").value("502"));

        when(providerUseCase.findByCode("500")).thenThrow(new RuntimeException("Boom"));
        MDC.put("requestId", "req-test-1");
        try {
            mockMvc.perform(get("/v1/providers/500"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.requestId").value("req-test-1"));
        } finally {
            MDC.clear();
        }

        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        assertThat(handler.handleMaxUploadSize(
                new MaxUploadSizeExceededException(5_000_000L),
                new MockHttpServletRequest("POST", "/v1/notifications/multipart")
        ).getStatus()).isEqualTo(413);

        mockMvc.perform(post("/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.destination").exists())
                .andExpect(jsonPath("$.errors.content").exists());

        mockMvc.perform(post("/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldExecuteCorrelationAndApiKeyFilters() throws Exception {
        RequestCorrelationFilter corrFilter = new RequestCorrelationFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/v1/notifications");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        corrFilter.doFilter(req, res, chain);
        assertThat(res.getHeader("X-Request-Id")).isNotBlank();
        verify(chain).doFilter(req, res);

        NotificationProperties props = new NotificationProperties();
        props.getSecurity().setApiKeyEnabled(true);
        props.getSecurity().setApiKey("top-secret");
        ApiKeyAuthFilter authFilter = new ApiKeyAuthFilter(props);

        MockHttpServletResponse unauthorized = new MockHttpServletResponse();
        FilterChain blockedChain = mock(FilterChain.class);
        authFilter.doFilter(new MockHttpServletRequest("GET", "/v1/notifications"), unauthorized, blockedChain);
        assertThat(unauthorized.getStatus()).isEqualTo(401);
        verify(blockedChain, never()).doFilter(any(), any());

        MockHttpServletRequest authorizedReq = new MockHttpServletRequest("GET", "/v1/notifications");
        authorizedReq.addHeader("X-API-Key", "top-secret");
        MockHttpServletResponse okRes = new MockHttpServletResponse();
        FilterChain okChain = mock(FilterChain.class);
        authFilter.doFilter(authorizedReq, okRes, okChain);
        verify(okChain).doFilter(authorizedReq, okRes);

        MockHttpServletRequest swaggerReq = new MockHttpServletRequest("GET", "/swagger-ui/index.html");
        FilterChain swaggerChain = mock(FilterChain.class);
        authFilter.doFilter(swaggerReq, new MockHttpServletResponse(), swaggerChain);
        verify(swaggerChain).doFilter(any(), any());

        MockHttpServletRequest webhookReq = new MockHttpServletRequest("POST", "/v1/webhooks/meta-wa");
        FilterChain webhookChain = mock(FilterChain.class);
        authFilter.doFilter(webhookReq, new MockHttpServletResponse(), webhookChain);
        verify(webhookChain).doFilter(any(), any());
    }
}
