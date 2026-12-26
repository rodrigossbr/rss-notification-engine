package br.com.rss.notificationengine.adapters.in.rest.controllers;

import br.com.rss.notificationengine.adapters.in.rest.response.WebhookProcessResponse;
import br.com.rss.notificationengine.core.domain.WebhookProcessResult;
import br.com.rss.notificationengine.core.usecase.ProcessInboundWebhookUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/v1/webhooks")
@RequiredArgsConstructor
@Tag(name = "Webhooks",
        description = "Recebimento de callbacks de entrega/leitura/bounce e verificação de desafio dos provedores")
public class WebhookController {

    private final ProcessInboundWebhookUseCase processInboundWebhookUseCase;

    @Operation(summary = "Verificação de desafio (challenge) de webhook",
            description = "Utilizado pela Meta WhatsApp Cloud API (hub.mode, hub.verify_token, hub.challenge).")
    @GetMapping(value = "/{providerCode}", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verifyChallenge(
            @PathVariable String providerCode,
            @RequestParam Map<String, String> queryParams
    ) {
        String challenge = processInboundWebhookUseCase.verifyChallenge(providerCode, queryParams);
        return ResponseEntity.ok(challenge);
    }

    @Operation(summary = "Receber eventos de webhook de um provedor cadastrado",
            description = "Suporta JSON (Resend, Meta WhatsApp, Evolution API, Webhook genérico) "
                    + "e form-urlencoded (Twilio StatusCallback).")
    @PostMapping(value = "/{providerCode}")
    public ResponseEntity<WebhookProcessResponse> receiveEvent(
            @PathVariable String providerCode,
            @RequestHeader Map<String, String> headers,
            @RequestBody(required = false) String rawBody,
            HttpServletRequest request
    ) {
        Map<String, String> normalizedHeaders = new LinkedHashMap<>();
        headers.forEach((k, v) -> {
            if (k != null) {
                normalizedHeaders.put(k.toLowerCase(), v);
            }
        });

        String contentType = request.getContentType();
        Map<String, String> formParams = isFormUrlEncoded(contentType)
                ? extractFormParams(request, rawBody)
                : Map.of();

        String requestUrl = buildFullRequestUrl(request);
        WebhookProcessResult result = processInboundWebhookUseCase.process(
                providerCode,
                requestUrl,
                normalizedHeaders,
                formParams,
                rawBody == null ? "" : rawBody
        );
        return ResponseEntity.ok(WebhookProcessResponse.fromDomain(result));
    }

    private boolean isFormUrlEncoded(String contentType) {
        return contentType != null && contentType.toLowerCase().contains(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    }

    private Map<String, String> extractFormParams(HttpServletRequest request, String rawBody) {
        Map<String, String> params = new LinkedHashMap<>();
        if (rawBody != null && !rawBody.isBlank()) {
            for (String pair : rawBody.split("&")) {
                if (pair.isBlank()) {
                    continue;
                }
                int idx = pair.indexOf('=');
                if (idx >= 0) {
                    String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                    String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                    params.put(key, val);
                } else {
                    params.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
                }
            }
        }
        if (params.isEmpty() && request.getParameterMap() != null) {
            request.getParameterMap().forEach((k, v) -> {
                if (v != null && v.length > 0) {
                    params.put(k, v[0]);
                }
            });
        }
        return params;
    }

    private String buildFullRequestUrl(HttpServletRequest request) {
        StringBuffer url = request.getRequestURL();
        if (url == null) {
            return "";
        }
        String query = request.getQueryString();
        return query == null || query.isBlank() ? url.toString() : url + "?" + query;
    }
}
