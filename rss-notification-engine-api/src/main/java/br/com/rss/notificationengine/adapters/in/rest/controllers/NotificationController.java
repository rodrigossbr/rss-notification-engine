package br.com.rss.notificationengine.adapters.in.rest.controllers;

import br.com.rss.notificationengine.adapters.in.rest.request.NotificationBatchRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.NotificationFilterRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.NotificationRequest;
import br.com.rss.notificationengine.adapters.in.rest.request.ReplayNotificationRequest;
import br.com.rss.notificationengine.adapters.in.rest.response.NotificationAcceptedResponse;
import br.com.rss.notificationengine.adapters.in.rest.response.NotificationLogResponse;
import br.com.rss.notificationengine.adapters.in.rest.response.NotificationStatsResponse;
import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.SendNotificationCommand;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.usecase.QueryNotificationLogUseCase;
import br.com.rss.notificationengine.core.usecase.SendNotificationUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Envio assíncrono, consulta paginada, estatísticas e reprocessamento")
public class NotificationController {

    private final SendNotificationUseCase sendNotificationUseCase;
    private final QueryNotificationLogUseCase queryNotificationLogUseCase;

    @Operation(summary = "Enviar notificação assíncrona",
            description = "Valida o payload, grava log de auditoria e enfileira no RabbitMQ.")
    @PostMapping
    public ResponseEntity<NotificationAcceptedResponse> send(
            @Parameter(description = "Chave opcional de idempotência para evitar duplicidade")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody @Valid NotificationRequest request
    ) {
        NotificationLog saved = sendNotificationUseCase.execute(request.toCommand(idempotencyKey));
        return ResponseEntity.accepted().body(NotificationAcceptedResponse.fromDomain(saved));
    }

    @Operation(summary = "Enviar notificação com upload direto de arquivos (multipart/form-data)",
            description = "Permite anexar arquivos binários diretamente (EMAIL, WHATSAPP e PUSH via ntfy) "
                    + "sem codificar manualmente em Base64.")
    @PostMapping(value = "/multipart", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<NotificationAcceptedResponse> sendMultipart(
            @Parameter(description = "Chave opcional de idempotência para evitar duplicidade")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam String destination,
            @RequestParam NotificationChannel channel,
            @RequestParam(required = false) String providerCode,
            @RequestParam(required = false) String subject,
            @RequestParam String body,
            @RequestParam(defaultValue = "false") boolean html,
            @RequestParam(required = false) Integer maxAttempts,
            @RequestParam(required = false) UUID sendId,
            @RequestPart(value = "files", required = false) List<MultipartFile> files
    ) {
        List<NotificationAttachment> attachments = new ArrayList<>();
        if (files != null) {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) {
                    continue;
                }
                try {
                    String originalName = file.getOriginalFilename();
                    String filename = (originalName != null && !originalName.isBlank())
                            ? originalName.trim()
                            : "arquivo-" + (attachments.size() + 1);
                    String contentType = file.getContentType() != null
                            ? file.getContentType()
                            : MediaType.APPLICATION_OCTET_STREAM_VALUE;
                    attachments.add(NotificationAttachment.builder()
                            .filename(filename)
                            .contentType(contentType)
                            .contentBase64(Base64.getEncoder().encodeToString(file.getBytes()))
                            .build());
                } catch (IOException ex) {
                    throw new BusinessException("Erro ao ler o arquivo enviado: " + ex.getMessage(), ex);
                }
            }
        }

        SendNotificationCommand command = SendNotificationCommand.builder()
                .sendId(sendId)
                .idempotencyKey(idempotencyKey)
                .destination(destination)
                .channel(channel)
                .providerCode(providerCode)
                .content(NotificationContent.builder()
                        .subject(subject)
                        .body(body)
                        .html(html)
                        .attachments(attachments)
                        .metadata(Map.of())
                        .build())
                .maxAttempts(maxAttempts)
                .build();

        NotificationLog saved = sendNotificationUseCase.execute(command);
        return ResponseEntity.accepted().body(NotificationAcceptedResponse.fromDomain(saved));
    }

    @Operation(summary = "Enviar notificações em lote",
            description = "Enfileira até 100 notificações em uma única chamada.")
    @PostMapping("/batch")
    public ResponseEntity<List<NotificationAcceptedResponse>> sendBatch(
            @RequestBody @Valid NotificationBatchRequest request
    ) {
        List<SendNotificationCommand> commands = request.notifications().stream()
                .map(item -> item.toCommand(null))
                .toList();
        List<NotificationAcceptedResponse> responses = sendNotificationUseCase.executeBatch(commands).stream()
                .map(NotificationAcceptedResponse::fromDomain)
                .toList();
        return ResponseEntity.accepted().body(responses);
    }

    @Operation(summary = "Pesquisar logs de notificações com paginação")
    @GetMapping
    public ResponseEntity<PagedModel<NotificationLogResponse>> search(
            @ParameterObject @ModelAttribute NotificationFilterRequest filter,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<NotificationLogResponse> page = queryNotificationLogUseCase
                .search(filter.toFilter(), pageable)
                .map(NotificationLogResponse::fromDomain);
        return ResponseEntity.ok(new PagedModel<>(page));
    }

    @Operation(summary = "Buscar log de notificação por ID")
    @GetMapping("/{id}")
    public ResponseEntity<NotificationLogResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(NotificationLogResponse.fromDomain(queryNotificationLogUseCase.findById(id)));
    }

    @Operation(summary = "Buscar logs por sendId")
    @GetMapping("/send/{sendId}")
    public ResponseEntity<List<NotificationLogResponse>> getBySendId(@PathVariable UUID sendId) {
        List<NotificationLogResponse> logs = queryNotificationLogUseCase.findBySendId(sendId).stream()
                .map(NotificationLogResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(logs);
    }

    @Operation(summary = "Reprocessar (replay) notificação com status FAILED ou DLQ")
    @PostMapping("/{id}/replay")
    public ResponseEntity<NotificationAcceptedResponse> replay(
            @PathVariable UUID id,
            @RequestBody(required = false) ReplayNotificationRequest request
    ) {
        String overrideProvider = request != null ? request.overrideProviderCode() : null;
        NotificationLog requeued = queryNotificationLogUseCase.replay(id, overrideProvider);
        return ResponseEntity.accepted().body(NotificationAcceptedResponse.fromDomain(requeued));
    }

    @Operation(summary = "Obter estatísticas agregadas de envios (dashboard)")
    @GetMapping("/stats")
    public ResponseEntity<NotificationStatsResponse> getStats() {
        return ResponseEntity.ok(NotificationStatsResponse.fromDomain(queryNotificationLogUseCase.getStats()));
    }
}
