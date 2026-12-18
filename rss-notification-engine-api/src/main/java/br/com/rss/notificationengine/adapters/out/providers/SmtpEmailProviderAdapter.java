package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SmtpEmailProviderAdapter implements NotificationProviderStrategy {

    private final SmtpMailSenderFactory mailSenderFactory;

    @Override
    public ProviderType getType() {
        return ProviderType.SMTP;
    }

    @Override
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        try {
            JavaMailSender sender = mailSenderFactory.create(config);
            MimeMessage mimeMessage = sender.createMimeMessage();
            List<NotificationAttachment> attachments = notification.content().safeAttachments();
            boolean multipart = !attachments.isEmpty();

            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    multipart,
                    StandardCharsets.UTF_8.name()
            );

            String from = config.settingOrDefault("from", "no-reply@rss-notification.local");
            String subject = notification.content().subject() != null
                    ? notification.content().subject()
                    : "Notificação";

            helper.setFrom(from);
            helper.setTo(notification.destination());
            helper.setSubject(subject);
            helper.setText(notification.content().body(), notification.content().html());

            for (NotificationAttachment attachment : attachments) {
                byte[] bytes = Base64.getDecoder().decode(attachment.contentBase64());
                String contentType = attachment.contentType() != null
                        ? attachment.contentType()
                        : "application/octet-stream";
                helper.addAttachment(attachment.filename(), new ByteArrayResource(bytes), contentType);
            }

            sender.send(mimeMessage);
            String messageId = mimeMessage.getMessageID();
            if (messageId == null || messageId.isBlank()) {
                messageId = "smtp-" + UUID.randomUUID();
            }

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.SMTP)
                    .providerMessageId(messageId)
                    .rawResponse("SMTP accepted")
                    .build();
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro no envio SMTP: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
