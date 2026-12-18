package br.com.rss.notificationengine.adapters.in.rest.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "ProviderTestRequest", description = "Dados para testar o envio direto por um provedor")
public record ProviderTestRequest(
        @NotBlank(message = "O destino é obrigatório")
        @Schema(example = "teste@dominio.com")
        String destination,

        @Schema(example = "Teste de conectividade")
        String subject,

        @Schema(example = "Mensagem de validação do provedor")
        String message
) {
}
