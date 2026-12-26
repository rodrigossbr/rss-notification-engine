package br.com.rss.notificationengine.core.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum ProviderType {

    SMTP(
            "SMTP (Mailpit / Gmail / Brevo / Próprio)",
            Set.of(NotificationChannel.EMAIL),
            "100% grátis com Mailpit (local/Docker) ou servidor SMTP próprio; free tier com Gmail/Brevo/Zoho",
            true,
            false,
            true,
            List.of("host", "port", "from"),
            List.of("username", "auth", "starttls", "ssl"),
            List.of("password")
    ),
    RESEND(
            "Resend Email API",
            Set.of(NotificationChannel.EMAIL),
            "Free tier: 3.000 e-mails/mês (100/dia) via API REST com webhooks de entrega e bounce",
            false,
            true,
            true,
            List.of("apiKey", "from"),
            List.of("baseUrl", "webhookSecret"),
            List.of("apiKey", "webhookSecret")
    ),
    NTFY(
            "ntfy Push (Open-Source)",
            Set.of(NotificationChannel.PUSH),
            "100% grátis e open-source (self-hosted no Docker ou servidor público ntfy.sh)",
            true,
            false,
            true,
            List.of("baseUrl"),
            List.of("defaultPriority", "accessToken"),
            List.of("accessToken")
    ),
    FCM(
            "Firebase Cloud Messaging (HTTP v1)",
            Set.of(NotificationChannel.PUSH),
            "100% grátis e ilimitado pelo Google Firebase (Android, iOS e Web Push)",
            false,
            false,
            false,
            List.of("projectId", "accessToken"),
            List.of("baseUrl"),
            List.of("accessToken")
    ),
    META_WHATSAPP(
            "Meta WhatsApp Business Cloud API",
            Set.of(NotificationChannel.WHATSAPP),
            "API oficial da Meta com sandbox gratuito para testes, conversas de serviço gratuitas e webhooks oficiais",
            false,
            true,
            true,
            List.of("phoneNumberId", "accessToken"),
            List.of("apiVersion", "baseUrl", "webhookVerifyToken", "webhookSecret"),
            List.of("accessToken", "webhookVerifyToken", "webhookSecret")
    ),
    EVOLUTION_API(
            "Evolution API (WhatsApp Self-Hosted)",
            Set.of(NotificationChannel.WHATSAPP),
            "100% grátis e open-source self-hosted via Docker com webhooks de status (não-oficial frente à Meta)",
            true,
            true,
            true,
            List.of("baseUrl", "instance", "apiKey"),
            List.of("webhookSecret"),
            List.of("apiKey", "webhookSecret")
    ),
    TWILIO(
            "Twilio Programmable SMS",
            Set.of(NotificationChannel.SMS),
            "Conta trial gratuita com crédito inicial e StatusCallback webhook de entrega",
            false,
            true,
            false,
            List.of("accountSid", "authToken", "fromNumber"),
            List.of("baseUrl", "statusCallbackUrl"),
            List.of("authToken")
    ),
    WEBHOOK(
            "Webhook HTTP Genérico",
            Set.of(
                    NotificationChannel.EMAIL,
                    NotificationChannel.SMS,
                    NotificationChannel.WHATSAPP,
                    NotificationChannel.PUSH
            ),
            "100% grátis: dispara POST JSON para qualquer endpoint externo e aceita callbacks de status",
            true,
            true,
            true,
            List.of("url"),
            List.of("authHeader", "authValue", "webhookSecret"),
            List.of("authValue", "webhookSecret")
    ),
    MOCK(
            "Mock / Simulador Local",
            Set.of(
                    NotificationChannel.EMAIL,
                    NotificationChannel.SMS,
                    NotificationChannel.WHATSAPP,
                    NotificationChannel.PUSH
            ),
            "100% grátis: registra o envio no log sem chamadas externas (suporta simulateFailure=true para testes)",
            true,
            false,
            true,
            List.of(),
            List.of("simulateFailure"),
            List.of()
    );

    private final String displayName;
    private final Set<NotificationChannel> supportedChannels;
    private final String freeTierInfo;
    private final boolean selfHostedCapable;
    private final boolean webhookSupported;
    private final boolean attachmentsSupported;
    private final List<String> requiredSettings;
    private final List<String> optionalSettings;
    private final List<String> secretSettings;

    public boolean supports(NotificationChannel channel) {
        return supportedChannels.contains(channel);
    }
}
