package br.com.rss.notificationengine.adapters.in.rest.controllers;

import br.com.rss.notificationengine.adapters.in.rest.request.TemplateFilterRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.TemplatePreviewRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.TemplateRequest;
import br.com.rss.notificationengine.adapters.in.rest.response.TemplatePreviewResponse;
import br.com.rss.notificationengine.adapters.in.rest.response.TemplateResponse;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplatePreviewResult;
import br.com.rss.notificationengine.core.usecase.ManageTemplateUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/v1/templates")
@RequiredArgsConstructor
@Tag(name = "Templates", description = "CRUD, extração automática de variáveis e preview de templates FreeMarker")
public class TemplateController {

    private final ManageTemplateUseCase manageTemplateUseCase;

    @Operation(summary = "Pesquisar templates com filtros e paginação")
    @GetMapping
    public ResponseEntity<PagedModel<TemplateResponse>> search(
            @ParameterObject @ModelAttribute TemplateFilterRequest filter,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<TemplateResponse> page = manageTemplateUseCase
                .search(filter.toFilter(), pageable)
                .map(TemplateResponse::fromDomain);
        return ResponseEntity.ok(new PagedModel<>(page));
    }

    @Operation(summary = "Buscar template pela chave")
    @GetMapping("/{templateKey}")
    public ResponseEntity<TemplateResponse> getByKey(@PathVariable String templateKey) {
        return ResponseEntity.ok(TemplateResponse.fromDomain(manageTemplateUseCase.findByKey(templateKey)));
    }

    @Operation(summary = "Criar novo template")
    @PostMapping
    public ResponseEntity<TemplateResponse> create(@RequestBody @Valid TemplateRequest request) {
        Template saved = manageTemplateUseCase.create(request.toDomain());
        return ResponseEntity.status(HttpStatus.CREATED).body(TemplateResponse.fromDomain(saved));
    }

    @Operation(summary = "Atualizar template existente")
    @PutMapping("/{templateKey}")
    public ResponseEntity<TemplateResponse> update(
            @PathVariable String templateKey,
            @RequestBody @Valid TemplateRequest request
    ) {
        Template updated = manageTemplateUseCase.update(templateKey, request.toDomain());
        return ResponseEntity.ok(TemplateResponse.fromDomain(updated));
    }

    @Operation(summary = "Remover template")
    @DeleteMapping("/{templateKey}")
    public ResponseEntity<Void> delete(@PathVariable String templateKey) {
        manageTemplateUseCase.delete(templateKey);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Pré-visualizar template salvo com parâmetros de exemplo")
    @PostMapping("/{templateKey}/preview")
    public ResponseEntity<TemplatePreviewResponse> previewByKey(
            @PathVariable String templateKey,
            @RequestBody(required = false) Map<String, Object> params
    ) {
        TemplatePreviewResult result = manageTemplateUseCase.previewByKey(templateKey, params);
        return ResponseEntity.ok(TemplatePreviewResponse.fromDomain(result));
    }

    @Operation(summary = "Pré-visualizar template inline sem persistir (ideal para editor no frontend)")
    @PostMapping("/preview")
    public ResponseEntity<TemplatePreviewResponse> previewInline(
            @RequestBody TemplatePreviewRequest request
    ) {
        TemplatePreviewResult result = manageTemplateUseCase.previewInline(
                request.subjectTemplate(),
                request.bodyTemplate(),
                Boolean.TRUE.equals(request.html()),
                request.params()
        );
        return ResponseEntity.ok(TemplatePreviewResponse.fromDomain(result));
    }
}
