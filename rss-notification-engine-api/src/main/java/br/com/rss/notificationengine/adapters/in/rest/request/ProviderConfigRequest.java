package br.com.rss.notificationengine.adapters.in.rest.request;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

@Schema(name = "ProviderConfigRequest", description = "Configuração de provedor para envio de notificações")
public record ProviderConfigRequest(
        @Schema(description = "Código único do provedor (obrigatório na criação)", example = "resend-prod")
        String code,

        @NotBlank(message = "O nome do provedor é obrigatório")
        @Schema(description = "Nome amigável do provedor", example = "Resend Produção")
        String name,

        @NotNull(message = "O canal é obrigatório")
        @Schema(description = "Canal atendido pelo provedor", example = "EMAIL")
        NotificationChannel channel,

        @NotNull(message = "O tipo de provedor é obrigatório")
        @Schema(description = "Tipo/adaptador do provedor", example = "RESEND")
        ProviderType type,

        @Schema(description = "Se o provedor está habilitado", example = "true")
        Boolean enabled,

        @Min(value = 0, message = "A prioridade deve ser >= 0")
        @Schema(description = "Ordem de prioridade (menor valor tenta primeiro; fallback automático segue esta ordem)",
                example = "10")
        Integer priority,

        @Schema(description = "Descrição opcional")
        String description,

        @Schema(description = "Chaves de configuração específicas do tipo de provedor")
        Map<String, String> settings
) {
    public ProviderConfig toDomain() {
        return ProviderConfig.builder()
                .code(code)
                .name(name)
                .channel(channel)
                .type(type)
                .enabled(enabled == null || enabled)
                .priority(priority == null ? 10 : priority)
                .description(description)
                .settings(settings == null ? Map.of() : settings)
                .build();
    }
}
