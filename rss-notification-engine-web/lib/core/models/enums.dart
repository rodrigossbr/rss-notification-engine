import 'package:material_ui/material_ui.dart';

enum NotificationChannel {
  email('EMAIL', 'E-mail', Icons.email_outlined, 'usuario@dominio.com'),
  push('PUSH', 'Push', Icons.notifications_active_outlined, 'meu-topico-ntfy'),
  whatsapp('WHATSAPP', 'WhatsApp', Icons.chat_outlined, '+5551999999999'),
  sms('SMS', 'SMS', Icons.sms_outlined, '+5551999999999');

  const NotificationChannel(
    this.apiValue,
    this.label,
    this.icon,
    this.destinationHint,
  );

  final String apiValue;
  final String label;
  final IconData icon;
  final String destinationHint;

  static NotificationChannel fromApi(String? value) {
    return NotificationChannel.values.firstWhere(
      (c) => c.apiValue.toUpperCase() == (value ?? '').toUpperCase(),
      orElse: () => NotificationChannel.email,
    );
  }
}

enum NotificationStatus {
  pending('PENDING', 'Pendente'),
  queued('QUEUED', 'Na fila'),
  processing('PROCESSING', 'Processando'),
  retrying('RETRYING', 'Retentando'),
  sent('SENT', 'Enviada'),
  delivered('DELIVERED', 'Entregue'),
  read('READ', 'Lida'),
  bounced('BOUNCED', 'Bounce'),
  failed('FAILED', 'Falhou'),
  dlq('DLQ', 'DLQ');

  const NotificationStatus(this.apiValue, this.label);

  final String apiValue;
  final String label;

  bool get canReplay => this == failed || this == dlq || this == bounced;

  static NotificationStatus fromApi(String? value) {
    return NotificationStatus.values.firstWhere(
      (s) => s.apiValue.toUpperCase() == (value ?? '').toUpperCase(),
      orElse: () => NotificationStatus.pending,
    );
  }
}

enum ProviderType {
  smtp('SMTP', 'SMTP'),
  resend('RESEND', 'Resend'),
  ntfy('NTFY', 'ntfy'),
  fcm('FCM', 'Firebase Cloud Messaging'),
  metaWhatsapp('META_WHATSAPP', 'Meta WhatsApp Cloud'),
  evolutionApi('EVOLUTION_API', 'Evolution API'),
  twilio('TWILIO', 'Twilio SMS'),
  webhook('WEBHOOK', 'Webhook HTTP'),
  mock('MOCK', 'Mock Local');

  const ProviderType(this.apiValue, this.label);

  final String apiValue;
  final String label;

  static ProviderType fromApi(String? value) {
    return ProviderType.values.firstWhere(
      (t) => t.apiValue.toUpperCase() == (value ?? '').toUpperCase(),
      orElse: () => ProviderType.mock,
    );
  }
}
