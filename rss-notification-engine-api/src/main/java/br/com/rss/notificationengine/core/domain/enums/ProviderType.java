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
            List.of("host", "port", "from"),
            List.of("password")
    ),
    RESEND(
            "Resend Email API",
            Set.of(NotificationChannel.EMAIL),
            "Free tier: 3.000 e-mails/mês (100/dia) via API REST",
            false,
            List.of("apiKey", "from"),
            List.of("apiKey")
    ),
    NTFY(
            "ntfy Push (Open-Source)",
            Set.of(NotificationChannel.PUSH),
            "100% grátis e open-source (self-hosted no Docker ou servidor público ntfy.sh)",
            true,
            List.of("baseUrl"),
            List.of("accessToken")
    ),
    FCM(
            "Firebase Cloud Messaging (HTTP v1)",
            Set.of(NotificationChannel.PUSH),
            "100% grátis e ilimitado pelo Google Firebase (Android, iOS e Web Push)",
            false,
            List.of("projectId", "accessToken"),
            List.of("accessToken")
    ),
    META_WHATSAPP(
            "Meta WhatsApp Business Cloud API",
            Set.of(NotificationChannel.WHATSAPP),
            "API oficial da Meta com sandbox gratuito para testes e conversas de serviço gratuitas",
            false,
            List.of("phoneNumberId", "accessToken"),
            List.of("accessToken")
    ),
    EVOLUTION_API(
            "Evolution API (WhatsApp Self-Hosted)",
            Set.of(NotificationChannel.WHATSAPP),
            "100% grátis e open-source self-hosted via Docker (não-oficial frente aos termos da Meta)",
            true,
            List.of("baseUrl", "instance", "apiKey"),
            List.of("apiKey")
    ),
    TWILIO(
            "Twilio Programmable SMS",
            Set.of(NotificationChannel.SMS),
            "Conta trial gratuita com crédito inicial para testes",
            false,
            List.of("accountSid", "authToken", "fromNumber"),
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
            "100% grátis: dispara POST JSON para qualquer endpoint externo (n8n, Zapier ou gateway próprio)",
            true,
            List.of("url"),
            List.of("authValue")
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
            List.of(),
            List.of()
    );

    private final String displayName;
    private final Set<NotificationChannel> supportedChannels;
    private final String freeTierInfo;
    private final boolean selfHostedCapable;
    private final List<String> requiredSettings;
    private final List<String> secretSettings;

    public boolean supports(NotificationChannel channel) {
        return supportedChannels.contains(channel);
    }
}
