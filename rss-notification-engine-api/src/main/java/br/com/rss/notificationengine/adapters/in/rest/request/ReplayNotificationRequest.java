package br.com.rss.notificationengine.adapters.in.rest.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ReplayNotificationRequest", description = "Opções opcionais ao reprocessar uma notificação falha/DLQ")
public record ReplayNotificationRequest(
        @Schema(description = "Código de provedor alternativo para esta nova tentativa (opcional)")
        String overrideProviderCode
) {
}
