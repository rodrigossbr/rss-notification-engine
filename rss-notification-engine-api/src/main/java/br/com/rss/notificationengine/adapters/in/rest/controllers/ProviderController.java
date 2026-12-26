package br.com.rss.notificationengine.adapters.in.rest.controllers;

import br.com.rss.notificationengine.adapters.in.rest.request.ProviderConfigRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.ProviderStatusRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.ProviderTestRequest;
import br.com.rss.notificationengine.adapters.in.rest.response.ProviderCatalogResponse;
import br.com.rss.notificationengine.adapters.in.rest.response.ProviderConfigResponse;
import br.com.rss.notificationengine.adapters.in.rest.response.ProviderTestResponse;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.usecase.ManageProviderUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/providers")
@RequiredArgsConstructor
@Tag(name = "Providers",
        description = "Catálogo de canais/provedores e gestão completa no MongoDB (segredos criptografados)")
public class ProviderController {

    private final ManageProviderUseCase manageProviderUseCase;

    @Operation(summary = "Obter catálogo de canais e tipos de provedores suportados",
            description = "Retorna metadados de campos obrigatórios, secretos e informações de free tier.")
    @GetMapping("/catalog")
    public ResponseEntity<ProviderCatalogResponse> getCatalog() {
        return ResponseEntity.ok(ProviderCatalogResponse.buildDefault(manageProviderUseCase.isReadOnly()));
    }

    @Operation(summary = "Listar provedores cadastrados no MongoDB")
    @GetMapping
    public ResponseEntity<List<ProviderConfigResponse>> list(
            @RequestParam(required = false) NotificationChannel channel
    ) {
        List<ProviderConfigResponse> list = manageProviderUseCase.listEffective(channel).stream()
                .map(this::toMaskedResponse)
                .toList();
        return ResponseEntity.ok(list);
    }

    @Operation(summary = "Buscar provedor por código")
    @GetMapping("/{code}")
    public ResponseEntity<ProviderConfigResponse> getByCode(@PathVariable String code) {
        return ResponseEntity.ok(toMaskedResponse(manageProviderUseCase.findByCode(code)));
    }

    @Operation(summary = "Cadastrar novo provedor no MongoDB")
    @PostMapping
    public ResponseEntity<ProviderConfigResponse> create(@RequestBody @Valid ProviderConfigRequest request) {
        ProviderConfig created = manageProviderUseCase.create(request.toDomain());
        return ResponseEntity.status(HttpStatus.CREATED).body(toMaskedResponse(created));
    }

    @Operation(summary = "Atualizar provedor no MongoDB (preserva segredos mascarados ou em branco)")
    @PutMapping("/{code}")
    public ResponseEntity<ProviderConfigResponse> update(
            @PathVariable String code,
            @RequestBody @Valid ProviderConfigRequest request
    ) {
        ProviderConfig updated = manageProviderUseCase.update(code, request.toDomain());
        return ResponseEntity.ok(toMaskedResponse(updated));
    }

    @Operation(summary = "Habilitar ou desabilitar provedor")
    @PatchMapping("/{code}/status")
    public ResponseEntity<ProviderConfigResponse> toggleStatus(
            @PathVariable String code,
            @RequestBody @Valid ProviderStatusRequest request
    ) {
        ProviderConfig updated = manageProviderUseCase.toggleEnabled(code, request.enabled());
        return ResponseEntity.ok(toMaskedResponse(updated));
    }

    @Operation(summary = "Remover provedor do MongoDB")
    @DeleteMapping("/{code}")
    public ResponseEntity<Void> delete(@PathVariable String code) {
        manageProviderUseCase.delete(code);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Disparar envio de teste síncrono para validar credenciais do provedor")
    @PostMapping("/{code}/test")
    public ResponseEntity<ProviderTestResponse> test(
            @PathVariable String code,
            @RequestBody @Valid ProviderTestRequest request
    ) {
        NotificationDispatchResult result = manageProviderUseCase.testProvider(
                code,
                request.destination(),
                request.subject(),
                request.message()
        );
        return ResponseEntity.ok(ProviderTestResponse.fromDomain(result));
    }

    private ProviderConfigResponse toMaskedResponse(ProviderConfig config) {
        return ProviderConfigResponse.fromDomain(config, manageProviderUseCase.maskSecrets(config));
    }
}
