package br.com.rss.notificationengine.adapters.in.rest;

import br.com.rss.notificationengine.adapters.in.rest.controllers.NotificationController;
import br.com.rss.notificationengine.adapters.in.rest.controllers.ProviderController;
import br.com.rss.notificationengine.adapters.in.rest.controllers.TemplateController;
import br.com.rss.notificationengine.adapters.in.rest.filters.ApiKeyAuthFilter;
import br.com.rss.notificationengine.adapters.in.rest.filters.RequestCorrelationFilter;
import br.com.rss.notificationengine.adapters.in.rest.handlers.GlobalExceptionHandler;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplatePreviewResult;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.DuplicateResourceException;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.usecase.ManageProviderUseCase;
import br.com.rss.notificationengine.core.usecase.ManageTemplateUseCase;
import br.com.rss.notificationengine.core.usecase.QueryNotificationLogUseCase;
import br.com.rss.notificationengine.core.usecase.SendNotificationUseCase;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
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
    private ManageTemplateUseCase templateUseCase;
    @Mock
    private ManageProviderUseCase providerUseCase;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new NotificationController(sendUseCase, queryUseCase),
                        new TemplateController(templateUseCase),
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
                .content(NotificationContent.builder().subject("Oi").body("Corpo").build())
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
                .byProvider(Map.of("smtp-default", 5L)).sentLast24Hours(5).failedLast24Hours(0).build());

        mockMvc.perform(post("/v1/notifications")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "destination": "user@rss.dev",
                                  "channel": "EMAIL",
                                  "content": { "subject": "Oi", "body": "Corpo", "html": false }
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
                .andExpect(jsonPath("$.id").value(id.toString()));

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
    void shouldHandleTemplateEndpoints() throws Exception {
        Template tpl = Template.builder()
                .id(UUID.randomUUID())
                .templateKey("welcome")
                .name("Welcome")
                .channel(NotificationChannel.EMAIL)
                .subjectTemplate("Hi ${name}")
                .bodyTemplate("Hello ${name}")
                .active(true)
                .variables(List.of("name"))
                .build();

        when(templateUseCase.search(any(), any())).thenReturn(new PageImpl<>(List.of(tpl)));
        when(templateUseCase.findByKey("welcome")).thenReturn(tpl);
        when(templateUseCase.create(any())).thenReturn(tpl);
        when(templateUseCase.update(eq("welcome"), any())).thenReturn(tpl);
        when(templateUseCase.previewByKey(eq("welcome"), any())).thenReturn(TemplatePreviewResult.builder()
                .renderedSubject("Hi Ana").renderedBody("Hello Ana")
                .extractedVariables(List.of("name")).missingVariables(List.of()).build());
        when(templateUseCase.previewInline(any(), any(), eq(false), any())).thenReturn(TemplatePreviewResult.builder()
                .renderedBody("Hello Ana").extractedVariables(List.of("name")).missingVariables(List.of()).build());

        mockMvc.perform(get("/v1/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].templateKey").value("welcome"));

        mockMvc.perform(get("/v1/templates/welcome"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Welcome"));

        mockMvc.perform(post("/v1/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "templateKey": "welcome",
                                  "name": "Welcome",
                                  "channel": "EMAIL",
                                  "bodyTemplate": "Hello ${name}"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/v1/templates/welcome")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Welcome",
                                  "channel": "EMAIL",
                                  "bodyTemplate": "Hello ${name}"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/v1/templates/welcome/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renderedBody").value("Hello Ana"));

        mockMvc.perform(post("/v1/templates/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bodyTemplate\":\"Hello ${name}\",\"params\":{\"name\":\"Ana\"}}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/v1/templates/welcome"))
                .andExpect(status().isNoContent());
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
                .source("DATABASE")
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

        mockMvc.perform(get("/v1/providers/catalog"))
                .andExpect(status().isOk())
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
        when(templateUseCase.findByKey("404")).thenThrow(new ResourceNotFoundException("Not found"));
        mockMvc.perform(get("/v1/templates/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"));

        when(templateUseCase.findByKey("409")).thenThrow(new DuplicateResourceException("Exists"));
        mockMvc.perform(get("/v1/templates/409"))
                .andExpect(status().isConflict());

        when(templateUseCase.findByKey("422")).thenThrow(new BusinessException("Invalid"));
        mockMvc.perform(get("/v1/templates/422"))
                .andExpect(status().isUnprocessableContent());

        when(providerUseCase.findByCode("502"))
                .thenThrow(new ProviderDeliveryException("502", "Down", true));
        mockMvc.perform(get("/v1/providers/502"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.providerCode").value("502"));

        when(templateUseCase.findByKey("500")).thenThrow(new RuntimeException("Boom"));
        mockMvc.perform(get("/v1/templates/500"))
                .andExpect(status().isInternalServerError());

        mockMvc.perform(post("/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.destination").exists());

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
    }
}
