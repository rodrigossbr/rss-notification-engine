package br.com.rss.notificationengine.adapters.in.rest.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(name = "TemplatePreviewRequest", description = "Dados para pré-visualização de template")
public record TemplatePreviewRequest(
        @Schema(description = "Assunto em FreeMarker (usado no preview inline)")
        String subjectTemplate,

        @Schema(description = "Corpo em FreeMarker (usado no preview inline)")
        String bodyTemplate,

        @Schema(description = "Se o corpo deve usar escape HTML (usado no preview inline)")
        Boolean html,

        @Schema(description = "Parâmetros de exemplo para renderização")
        Map<String, Object> params
) {
}
