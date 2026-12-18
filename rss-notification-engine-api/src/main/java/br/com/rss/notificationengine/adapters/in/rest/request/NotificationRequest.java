package br.com.rss.notificationengine.adapters.in.rest.request;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationTemplateRef;
import br.com.rss.notificationengine.core.domain.SendNotificationCommand;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Schema(name = "NotificationRequest", description = "Payload para envio assíncrono de notificação")
public record NotificationRequest(
        @Schema(description = "Identificador de agrupamento/lote de envio (opcional; gerado se omitido)")
        UUID sendId,

        @Schema(description = "Chave de idempotência para evitar duplicidade (ou header Idempotency-Key)")
        String idempotencyKey,

        @NotBlank(message = "O destino é obrigatório")
        @Schema(description = "Destino: e-mail, telefone E.164 (+55...), tópico ntfy ou token FCM",
                example = "usuario@dominio.com")
        String destination,

        @NotNull(message = "O canal é obrigatório")
        @Schema(description = "Canal de envio", example = "EMAIL")
        NotificationChannel channel,

        @Schema(description = "Código do provedor específico (opcional; se omitido usa prioridade e fallback automático)",
                example = "smtp-mailpit")
        String providerCode,

        @Valid
        @Schema(description = "Conteúdo da mensagem (obrigatório quando não usar template)")
        NotificationContentRequest content,

        @Valid
        @Schema(description = "Referência a um template cadastrado (opcional)")
        NotificationTemplateRequest template,

        @Min(value = 1, message = "maxAttempts mínimo é 1")
        @Max(value = 10, message = "maxAttempts máximo é 10")
        @Schema(description = "Máximo de tentativas em caso de erro transitório (padrão: 3)", example = "3")
        Integer maxAttempts
) {
    public SendNotificationCommand toCommand(String headerIdempotencyKey) {
        String effectiveIdempotency = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey
                : headerIdempotencyKey;

        NotificationContent domainContent = content == null ? null : NotificationContent.builder()
                .subject(content.subject())
                .body(content.body())
                .html(Boolean.TRUE.equals(content.html()))
                .attachments(content.attachments() == null ? List.of() : content.attachments().stream()
                        .map(att -> NotificationAttachment.builder()
                                .filename(att.filename())
                                .contentType(att.contentType())
                                .contentBase64(att.contentBase64())
                                .build())
                        .toList())
                .metadata(content.metadata() == null ? Map.of() : content.metadata())
                .build();

        NotificationTemplateRef domainTemplate = template == null ? null : NotificationTemplateRef.builder()
                .templateKey(template.templateKey())
                .params(template.params() == null ? Map.of() : template.params())
                .build();

        return SendNotificationCommand.builder()
                .sendId(sendId)
                .idempotencyKey(effectiveIdempotency)
                .destination(destination)
                .channel(channel)
                .providerCode(providerCode)
                .content(domainContent)
                .template(domainTemplate)
                .maxAttempts(maxAttempts)
                .build();
    }

    @Schema(name = "NotificationContentRequest", description = "Conteúdo textual/HTML, anexos e metadados")
    public record NotificationContentRequest(
            @Schema(description = "Assunto/título (usado em EMAIL e PUSH)", example = "Bem-vindo!")
            String subject,

            @Schema(description = "Corpo da mensagem (pode ser omitido ao usar template)",
                    example = "Olá! Sua conta foi ativada com sucesso.")
            String body,

            @Schema(description = "Indica se o corpo é HTML (usado em EMAIL)", example = "false")
            Boolean html,

            @Valid
            @Schema(description = "Anexos em Base64 (suportado em EMAIL)")
            List<AttachmentRequest> attachments,

            @Schema(description = "Metadados extras por canal/provedor (ex: priority, tags para ntfy; data para FCM)")
            Map<String, String> metadata
    ) {
    }

    @Schema(name = "AttachmentRequest", description = "Anexo codificado em Base64")
    public record AttachmentRequest(
            @NotBlank(message = "filename do anexo é obrigatório")
            @Schema(example = "comprovante.pdf")
            String filename,

            @Schema(example = "application/pdf")
            String contentType,

            @NotBlank(message = "contentBase64 do anexo é obrigatório")
            String contentBase64
    ) {
    }

    @Schema(name = "NotificationTemplateRequest", description = "Dados do template FreeMarker")
    public record NotificationTemplateRequest(
            @NotBlank(message = "templateKey é obrigatória")
            @Schema(example = "welcome-email")
            String templateKey,

            @Schema(description = "Variáveis para preenchimento do template")
            Map<String, Object> params
    ) {
    }
}
