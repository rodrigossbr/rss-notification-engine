package br.com.rss.notificationengine.adapters.in.rest.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(name = "NotificationBatchRequest", description = "Envio de notificações em lote (até 100 itens)")
public record NotificationBatchRequest(
        @NotEmpty(message = "Informe ao menos uma notificação")
        @Size(max = 100, message = "Máximo de 100 notificações por lote")
        @Valid
        List<NotificationRequest> notifications
) {
}
