package br.com.rss.notificationengine.adapters.in.rest.request;

import jakarta.validation.constraints.NotNull;

public record ProviderStatusRequest(
        @NotNull(message = "O campo enabled é obrigatório")
        Boolean enabled
) {
}
