package br.com.rss.notificationengine.adapters.in.rest.request;

import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(name = "TemplateRequest", description = "Dados para criação ou atualização de template FreeMarker")
public record TemplateRequest(
        @Schema(description = "Chave única do template (obrigatória na criação)", example = "welcome-email")
        String templateKey,

        @NotBlank(message = "O nome do template é obrigatório")
        @Schema(description = "Nome amigável do template", example = "Boas-vindas por E-mail")
        String name,

        @Schema(description = "Descrição opcional do uso do template")
        String description,

        @NotNull(message = "O canal é obrigatório")
        @Schema(description = "Canal ao qual o template pertence", example = "EMAIL")
        NotificationChannel channel,

        @Schema(description = "Template do assunto/título (FreeMarker)", example = "Bem-vindo, ${name}!")
        String subjectTemplate,

        @NotBlank(message = "O corpo do template é obrigatório")
        @Schema(description = "Conteúdo do corpo em FreeMarker",
                example = "<h1>Olá, ${name}!</h1><p>Seu plano ${plan} está ativo.</p>")
        String bodyTemplate,

        @Schema(description = "Indica se o template renderiza HTML", example = "true")
        Boolean html,

        @Schema(description = "Indica se o template está ativo para envios", example = "true")
        Boolean active
) {
    public Template toDomain() {
        return Template.builder()
                .templateKey(templateKey)
                .name(name)
                .description(description)
                .channel(channel)
                .subjectTemplate(subjectTemplate)
                .bodyTemplate(bodyTemplate)
                .html(Boolean.TRUE.equals(html))
                .active(active == null || active)
                .build();
    }
}
