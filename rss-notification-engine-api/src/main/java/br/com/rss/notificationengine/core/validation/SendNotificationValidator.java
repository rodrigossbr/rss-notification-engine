package br.com.rss.notificationengine.core.validation;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.SendNotificationCommand;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class SendNotificationValidator implements Validator<SendNotificationCommand> {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "^\\+?[1-9][0-9]{7,14}$"
    );
    private static final int MAX_ATTACHMENTS = 5;
    private static final int MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024;
    private static final int MAX_TOTAL_ATTACHMENTS_BYTES = 8 * 1024 * 1024;

    @Override
    public void validate(SendNotificationCommand command) {
        if (command == null) {
            throw new BusinessException("Os dados da notificação são obrigatórios.");
        }
        if (command.channel() == null) {
            throw new BusinessException("O canal de notificação é obrigatório.");
        }
        validateDestination(command.channel(), command.destination());
        validateContent(command.content());
        validateAttachments(command.channel(), command.content());
        if (command.maxAttempts() != null && (command.maxAttempts() < 1 || command.maxAttempts() > 10)) {
            throw new BusinessException("maxAttempts deve estar entre 1 e 10.");
        }
    }

    private void validateDestination(NotificationChannel channel, String destination) {
        if (destination == null || destination.isBlank()) {
            throw new BusinessException("O destino da notificação é obrigatório.");
        }
        String trimmed = destination.trim();
        switch (channel) {
            case EMAIL -> {
                if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
                    throw new BusinessException("Destino inválido para o canal EMAIL: " + trimmed);
                }
            }
            case SMS, WHATSAPP -> {
                if (!PHONE_PATTERN.matcher(trimmed).matches()) {
                    throw new BusinessException(
                            "Destino inválido para " + channel + ". Utilize formato E.164 (ex: +5551999999999)."
                    );
                }
            }
            case PUSH -> {
                if (trimmed.length() < 2) {
                    throw new BusinessException(
                            "Destino inválido para PUSH. Informe um tópico (ntfy) ou token de dispositivo (FCM)."
                    );
                }
            }
        }
    }

    private void validateContent(NotificationContent content) {
        if (content == null || content.body() == null || content.body().isBlank()) {
            throw new BusinessException("O corpo da mensagem (content.body) é obrigatório.");
        }
    }

    private void validateAttachments(NotificationChannel channel, NotificationContent content) {
        if (content == null || content.safeAttachments().isEmpty()) {
            return;
        }
        List<NotificationAttachment> attachments = content.safeAttachments();
        if (!channel.isAttachmentsSupported()) {
            throw new BusinessException("O canal " + channel + " não suporta anexos.");
        }
        if (attachments.size() > MAX_ATTACHMENTS) {
            throw new BusinessException("Número máximo de anexos excedido (máximo: " + MAX_ATTACHMENTS + ").");
        }
        long totalBytes = 0;
        for (NotificationAttachment attachment : attachments) {
            if (attachment.filename() == null || attachment.filename().isBlank()) {
                throw new BusinessException("Todo anexo deve informar o nome do arquivo (filename).");
            }
            if (attachment.contentBase64() == null || attachment.contentBase64().isBlank()) {
                throw new BusinessException("O anexo '" + attachment.filename() + "' está sem conteúdo Base64.");
            }
            byte[] decoded;
            try {
                decoded = Base64.getDecoder().decode(attachment.contentBase64());
            } catch (IllegalArgumentException ex) {
                throw new BusinessException("Conteúdo Base64 inválido no anexo '" + attachment.filename() + "'.", ex);
            }
            if (decoded.length == 0) {
                throw new BusinessException("O anexo '" + attachment.filename() + "' está vazio.");
            }
            if (decoded.length > MAX_ATTACHMENT_BYTES) {
                throw new BusinessException(
                        "Anexo '" + attachment.filename() + "' excede o limite de 5 MB."
                );
            }
            totalBytes += decoded.length;
            if (totalBytes > MAX_TOTAL_ATTACHMENTS_BYTES) {
                throw new BusinessException(
                        "O tamanho total dos anexos excede o limite de 8 MB por notificação."
                );
            }
        }
    }
}
