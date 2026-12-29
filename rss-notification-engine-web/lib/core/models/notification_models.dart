import 'enums.dart';

class NotificationAttachmentPayload {
  const NotificationAttachmentPayload({
    required this.filename,
    this.contentType,
    required this.contentBase64,
    this.sizeBytes = 0,
  });

  final String filename;
  final String? contentType;
  final String contentBase64;
  final int sizeBytes;

  Map<String, dynamic> toJson() => {
    'filename': filename,
    if (contentType != null && contentType!.isNotEmpty)
      'contentType': contentType,
    'contentBase64': contentBase64,
  };
}

class AttachmentSummaryModel {
  const AttachmentSummaryModel({
    required this.filename,
    required this.contentType,
    required this.sizeBytes,
  });

  final String filename;
  final String contentType;
  final int sizeBytes;

  factory AttachmentSummaryModel.fromJson(Map<String, dynamic> json) {
    return AttachmentSummaryModel(
      filename: (json['filename'] ?? '').toString(),
      contentType: (json['contentType'] ?? 'application/octet-stream')
          .toString(),
      sizeBytes: (json['sizeBytes'] as num?)?.toInt() ?? 0,
    );
  }
}

class NotificationSendPayload {
  const NotificationSendPayload({
    this.sendId,
    this.idempotencyKey,
    required this.destination,
    required this.channel,
    this.providerCode,
    this.subject,
    required this.body,
    this.html = false,
    this.attachments = const [],
    this.metadata = const {},
    this.maxAttempts,
  });

  final String? sendId;
  final String? idempotencyKey;
  final String destination;
  final NotificationChannel channel;
  final String? providerCode;
  final String? subject;
  final String body;
  final bool html;
  final List<NotificationAttachmentPayload> attachments;
  final Map<String, String> metadata;
  final int? maxAttempts;

  Map<String, dynamic> toJson() => {
    if (sendId != null && sendId!.trim().isNotEmpty) 'sendId': sendId!.trim(),
    if (idempotencyKey != null && idempotencyKey!.trim().isNotEmpty)
      'idempotencyKey': idempotencyKey!.trim(),
    'destination': destination.trim(),
    'channel': channel.apiValue,
    if (providerCode != null && providerCode!.trim().isNotEmpty)
      'providerCode': providerCode!.trim(),
    'content': {
      if (subject != null && subject!.trim().isNotEmpty)
        'subject': subject!.trim(),
      'body': body,
      'html': html,
      if (attachments.isNotEmpty)
        'attachments': attachments.map((a) => a.toJson()).toList(),
      if (metadata.isNotEmpty) 'metadata': metadata,
    },
    if (maxAttempts != null) 'maxAttempts': maxAttempts,
  };
}

class NotificationAccepted {
  const NotificationAccepted({
    required this.id,
    required this.sendId,
    this.idempotencyKey,
    required this.channel,
    required this.destination,
    required this.status,
    this.createdAt,
  });

  final String id;
  final String sendId;
  final String? idempotencyKey;
  final NotificationChannel channel;
  final String destination;
  final NotificationStatus status;
  final DateTime? createdAt;

  factory NotificationAccepted.fromJson(Map<String, dynamic> json) {
    return NotificationAccepted(
      id: (json['id'] ?? '').toString(),
      sendId: (json['sendId'] ?? '').toString(),
      idempotencyKey: json['idempotencyKey'] as String?,
      channel: NotificationChannel.fromApi(json['channel'] as String?),
      destination: (json['destination'] ?? '').toString(),
      status: NotificationStatus.fromApi(json['status'] as String?),
      createdAt: _parseInstant(json['createdAt']),
    );
  }
}

class DeliveryAttemptModel {
  const DeliveryAttemptModel({
    required this.attemptNumber,
    required this.providerCode,
    required this.providerType,
    required this.success,
    this.providerMessageId,
    this.errorMessage,
    required this.durationMs,
    this.attemptedAt,
  });

  final int attemptNumber;
  final String providerCode;
  final ProviderType providerType;
  final bool success;
  final String? providerMessageId;
  final String? errorMessage;
  final int durationMs;
  final DateTime? attemptedAt;

  factory DeliveryAttemptModel.fromJson(Map<String, dynamic> json) {
    return DeliveryAttemptModel(
      attemptNumber: (json['attemptNumber'] as num?)?.toInt() ?? 0,
      providerCode: (json['providerCode'] ?? '').toString(),
      providerType: ProviderType.fromApi(json['providerType'] as String?),
      success: json['success'] == true,
      providerMessageId: json['providerMessageId'] as String?,
      errorMessage: json['errorMessage'] as String?,
      durationMs: (json['durationMs'] as num?)?.toInt() ?? 0,
      attemptedAt: _parseInstant(json['attemptedAt']),
    );
  }
}

class WebhookEventModel {
  const WebhookEventModel({
    required this.providerCode,
    required this.providerEvent,
    this.mappedStatus,
    this.detail,
    this.occurredAt,
    this.receivedAt,
  });

  final String providerCode;
  final String providerEvent;
  final NotificationStatus? mappedStatus;
  final String? detail;
  final DateTime? occurredAt;
  final DateTime? receivedAt;

  factory WebhookEventModel.fromJson(Map<String, dynamic> json) {
    final rawStatus = json['mappedStatus'] as String?;
    return WebhookEventModel(
      providerCode: (json['providerCode'] ?? '').toString(),
      providerEvent: (json['providerEvent'] ?? '').toString(),
      mappedStatus: rawStatus != null
          ? NotificationStatus.fromApi(rawStatus)
          : null,
      detail: json['detail'] as String?,
      occurredAt: _parseInstant(json['occurredAt']),
      receivedAt: _parseInstant(json['receivedAt']),
    );
  }
}

class NotificationLogModel {
  const NotificationLogModel({
    required this.id,
    required this.sendId,
    this.idempotencyKey,
    required this.destination,
    required this.channel,
    this.requestedProvider,
    this.usedProvider,
    this.subject,
    this.body,
    required this.html,
    required this.attachmentsCount,
    this.attachments = const [],
    required this.metadata,
    required this.status,
    required this.attemptCount,
    required this.maxAttempts,
    this.lastError,
    this.providerMessageId,
    required this.attempts,
    this.webhookEvents = const [],
    this.createdAt,
    this.updatedAt,
    this.sentAt,
    this.deliveredAt,
    this.readAt,
  });

  final String id;
  final String sendId;
  final String? idempotencyKey;
  final String destination;
  final NotificationChannel channel;
  final String? requestedProvider;
  final String? usedProvider;
  final String? subject;
  final String? body;
  final bool html;
  final int attachmentsCount;
  final List<AttachmentSummaryModel> attachments;
  final Map<String, String> metadata;
  final NotificationStatus status;
  final int attemptCount;
  final int maxAttempts;
  final String? lastError;
  final String? providerMessageId;
  final List<DeliveryAttemptModel> attempts;
  final List<WebhookEventModel> webhookEvents;
  final DateTime? createdAt;
  final DateTime? updatedAt;
  final DateTime? sentAt;
  final DateTime? deliveredAt;
  final DateTime? readAt;

  factory NotificationLogModel.fromJson(Map<String, dynamic> json) {
    final rawMeta = json['metadata'];
    final parsedMeta = <String, String>{};
    if (rawMeta is Map) {
      rawMeta.forEach((k, v) {
        if (v != null) parsedMeta[k.toString()] = v.toString();
      });
    }

    final rawAttempts = json['attempts'];
    final attempts = <DeliveryAttemptModel>[];
    if (rawAttempts is List) {
      for (final item in rawAttempts) {
        if (item is Map<String, dynamic>) {
          attempts.add(DeliveryAttemptModel.fromJson(item));
        }
      }
    }

    final rawWebhookEvents = json['webhookEvents'];
    final webhookEvents = <WebhookEventModel>[];
    if (rawWebhookEvents is List) {
      for (final item in rawWebhookEvents) {
        if (item is Map<String, dynamic>) {
          webhookEvents.add(WebhookEventModel.fromJson(item));
        }
      }
    }

    final rawAttachments = json['attachments'];
    final attachments = <AttachmentSummaryModel>[];
    if (rawAttachments is List) {
      for (final item in rawAttachments) {
        if (item is Map<String, dynamic>) {
          attachments.add(AttachmentSummaryModel.fromJson(item));
        }
      }
    }

    return NotificationLogModel(
      id: (json['id'] ?? '').toString(),
      sendId: (json['sendId'] ?? '').toString(),
      idempotencyKey: json['idempotencyKey'] as String?,
      destination: (json['destination'] ?? '').toString(),
      channel: NotificationChannel.fromApi(json['channel'] as String?),
      requestedProvider: json['requestedProvider'] as String?,
      usedProvider: json['usedProvider'] as String?,
      subject: json['subject'] as String?,
      body: json['body'] as String?,
      html: json['html'] == true,
      attachmentsCount:
          (json['attachmentsCount'] as num?)?.toInt() ?? attachments.length,
      attachments: attachments,
      metadata: parsedMeta,
      status: NotificationStatus.fromApi(json['status'] as String?),
      attemptCount: (json['attemptCount'] as num?)?.toInt() ?? 0,
      maxAttempts: (json['maxAttempts'] as num?)?.toInt() ?? 3,
      lastError: json['lastError'] as String?,
      providerMessageId: json['providerMessageId'] as String?,
      attempts: attempts,
      webhookEvents: webhookEvents,
      createdAt: _parseInstant(json['createdAt']),
      updatedAt: _parseInstant(json['updatedAt']),
      sentAt: _parseInstant(json['sentAt']),
      deliveredAt: _parseInstant(json['deliveredAt']),
      readAt: _parseInstant(json['readAt']),
    );
  }
}

class NotificationStatsModel {
  const NotificationStatsModel({
    required this.total,
    required this.byStatus,
    required this.byChannel,
    required this.byProvider,
    required this.sentLast24Hours,
    required this.failedLast24Hours,
  });

  final int total;
  final Map<String, int> byStatus;
  final Map<String, int> byChannel;
  final Map<String, int> byProvider;
  final int sentLast24Hours;
  final int failedLast24Hours;

  factory NotificationStatsModel.fromJson(Map<String, dynamic> json) {
    return NotificationStatsModel(
      total: (json['total'] as num?)?.toInt() ?? 0,
      byStatus: _parseCountMap(json['byStatus']),
      byChannel: _parseCountMap(json['byChannel']),
      byProvider: _parseCountMap(json['byProvider']),
      sentLast24Hours: (json['sentLast24Hours'] as num?)?.toInt() ?? 0,
      failedLast24Hours: (json['failedLast24Hours'] as num?)?.toInt() ?? 0,
    );
  }

  static Map<String, int> _parseCountMap(Object? raw) {
    final result = <String, int>{};
    if (raw is Map) {
      raw.forEach((k, v) {
        if (v is num) result[k.toString()] = v.toInt();
      });
    }
    return result;
  }
}

class PagedResponse<T> {
  const PagedResponse({
    required this.content,
    required this.page,
    required this.size,
    required this.totalElements,
    required this.totalPages,
  });

  final List<T> content;
  final int page;
  final int size;
  final int totalElements;
  final int totalPages;

  factory PagedResponse.fromJson(
    Map<String, dynamic> json,
    T Function(Map<String, dynamic>) itemParser,
  ) {
    final rawContent = json['content'] as List<dynamic>? ?? const [];
    final items = rawContent
        .whereType<Map<String, dynamic>>()
        .map(itemParser)
        .toList();

    final pageMeta = json['page'] as Map<String, dynamic>?;
    final page = (pageMeta?['number'] ?? json['number'] ?? 0) as num;
    final size = (pageMeta?['size'] ?? json['size'] ?? items.length) as num;
    final totalElements =
        (pageMeta?['totalElements'] ?? json['totalElements'] ?? items.length)
            as num;
    final totalPages =
        (pageMeta?['totalPages'] ?? json['totalPages'] ?? 1) as num;

    return PagedResponse<T>(
      content: items,
      page: page.toInt(),
      size: size.toInt(),
      totalElements: totalElements.toInt(),
      totalPages: totalPages.toInt(),
    );
  }
}

DateTime? _parseInstant(Object? value) {
  if (value == null) return null;
  if (value is String && value.isNotEmpty) {
    return DateTime.tryParse(value)?.toLocal();
  }
  return null;
}
