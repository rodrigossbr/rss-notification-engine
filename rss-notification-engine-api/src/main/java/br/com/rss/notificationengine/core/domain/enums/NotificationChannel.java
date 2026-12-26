package br.com.rss.notificationengine.core.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NotificationChannel {

    EMAIL(
            "email",
            "E-mail",
            "Envio de e-mails HTML ou texto simples com suporte a anexos",
            true,
            true
    ),
    SMS(
            "sms",
            "SMS",
            "Mensagens curtas via rede celular (E.164)",
            false,
            false
    ),
    WHATSAPP(
            "whatsapp",
            "WhatsApp",
            "Mensagens via Meta WhatsApp Cloud API ou Evolution API",
            false,
            true
    ),
    PUSH(
            "push",
            "Push Notification",
            "Notificações push via ntfy (open-source, com suporte a arquivos) ou Firebase Cloud Messaging (FCM v1)",
            true,
            true
    );

    private final String routingSegment;
    private final String displayName;
    private final String description;
    private final boolean subjectSupported;
    private final boolean attachmentsSupported;
}
