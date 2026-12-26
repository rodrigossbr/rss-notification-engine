import 'enums.dart';

class ChannelCatalogInfo {
  const ChannelCatalogInfo({
    required this.channel,
    required this.displayName,
    required this.description,
    required this.subjectSupported,
    required this.attachmentsSupported,
  });

  final NotificationChannel channel;
  final String displayName;
  final String description;
  final bool subjectSupported;
  final bool attachmentsSupported;

  factory ChannelCatalogInfo.fromJson(Map<String, dynamic> json) {
    return ChannelCatalogInfo(
      channel: NotificationChannel.fromApi(json['channel'] as String?),
      displayName: (json['displayName'] ?? '').toString(),
      description: (json['description'] ?? '').toString(),
      subjectSupported: json['subjectSupported'] == true,
      attachmentsSupported: json['attachmentsSupported'] == true,
    );
  }
}

class ProviderTypeCatalogInfo {
  const ProviderTypeCatalogInfo({
    required this.type,
    required this.displayName,
    required this.supportedChannels,
    required this.freeTierInfo,
    required this.selfHostedCapable,
    required this.webhookSupported,
    this.attachmentsSupported = false,
    required this.requiredSettings,
    required this.optionalSettings,
    required this.secretSettings,
  });

  final ProviderType type;
  final String displayName;
  final Set<NotificationChannel> supportedChannels;
  final String freeTierInfo;
  final bool selfHostedCapable;
  final bool webhookSupported;
  final bool attachmentsSupported;
  final List<String> requiredSettings;
  final List<String> optionalSettings;
  final List<String> secretSettings;

  factory ProviderTypeCatalogInfo.fromJson(Map<String, dynamic> json) {
    final channelsRaw = json['supportedChannels'] as List<dynamic>? ?? const [];
    final reqRaw = json['requiredSettings'] as List<dynamic>? ?? const [];
    final optRaw = json['optionalSettings'] as List<dynamic>? ?? const [];
    final secRaw = json['secretSettings'] as List<dynamic>? ?? const [];

    return ProviderTypeCatalogInfo(
      type: ProviderType.fromApi(json['type'] as String?),
      displayName: (json['displayName'] ?? '').toString(),
      supportedChannels: channelsRaw
          .map((c) => NotificationChannel.fromApi(c.toString()))
          .toSet(),
      freeTierInfo: (json['freeTierInfo'] ?? '').toString(),
      selfHostedCapable: json['selfHostedCapable'] == true,
      webhookSupported: json['webhookSupported'] == true,
      attachmentsSupported: json['attachmentsSupported'] == true,
      requiredSettings: reqRaw.map((e) => e.toString()).toList(),
      optionalSettings: optRaw.map((e) => e.toString()).toList(),
      secretSettings: secRaw.map((e) => e.toString()).toList(),
    );
  }
}

class ProviderCatalogModel {
  const ProviderCatalogModel({
    this.providersReadOnly = false,
    required this.channels,
    required this.providerTypes,
  });

  final bool providersReadOnly;
  final List<ChannelCatalogInfo> channels;
  final List<ProviderTypeCatalogInfo> providerTypes;

  List<ProviderTypeCatalogInfo> typesForChannel(NotificationChannel channel) {
    return providerTypes
        .where((t) => t.supportedChannels.contains(channel))
        .toList();
  }

  ProviderTypeCatalogInfo? findType(ProviderType type) {
    for (final info in providerTypes) {
      if (info.type == type) return info;
    }
    return null;
  }

  factory ProviderCatalogModel.fromJson(Map<String, dynamic> json) {
    final channelsRaw = json['channels'] as List<dynamic>? ?? const [];
    final typesRaw = json['providerTypes'] as List<dynamic>? ?? const [];

    return ProviderCatalogModel(
      providersReadOnly: json['providersReadOnly'] == true,
      channels: channelsRaw
          .whereType<Map<String, dynamic>>()
          .map(ChannelCatalogInfo.fromJson)
          .toList(),
      providerTypes: typesRaw
          .whereType<Map<String, dynamic>>()
          .map(ProviderTypeCatalogInfo.fromJson)
          .toList(),
    );
  }
}

class ProviderConfigModel {
  const ProviderConfigModel({
    required this.id,
    required this.code,
    required this.name,
    required this.channel,
    required this.type,
    required this.enabled,
    required this.priority,
    this.description,
    required this.settings,
    this.createdAt,
    this.updatedAt,
  });

  final String id;
  final String code;
  final String name;
  final NotificationChannel channel;
  final ProviderType type;
  final bool enabled;
  final int priority;
  final String? description;
  final Map<String, String> settings;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  factory ProviderConfigModel.fromJson(Map<String, dynamic> json) {
    final rawSettings = json['settings'];
    final settings = <String, String>{};
    if (rawSettings is Map) {
      rawSettings.forEach((k, v) {
        if (v != null) settings[k.toString()] = v.toString();
      });
    }

    return ProviderConfigModel(
      id: (json['id'] ?? '').toString(),
      code: (json['code'] ?? '').toString(),
      name: (json['name'] ?? '').toString(),
      channel: NotificationChannel.fromApi(json['channel'] as String?),
      type: ProviderType.fromApi(json['type'] as String?),
      enabled: json['enabled'] == true,
      priority: (json['priority'] as num?)?.toInt() ?? 10,
      description: json['description'] as String?,
      settings: settings,
      createdAt: _parseInstant(json['createdAt']),
      updatedAt: _parseInstant(json['updatedAt']),
    );
  }
}

class ProviderUpsertPayload {
  const ProviderUpsertPayload({
    required this.code,
    required this.name,
    required this.channel,
    required this.type,
    required this.enabled,
    required this.priority,
    this.description,
    required this.settings,
  });

  final String code;
  final String name;
  final NotificationChannel channel;
  final ProviderType type;
  final bool enabled;
  final int priority;
  final String? description;
  final Map<String, String> settings;

  Map<String, dynamic> toJson() => {
    'code': code.trim(),
    'name': name.trim(),
    'channel': channel.apiValue,
    'type': type.apiValue,
    'enabled': enabled,
    'priority': priority,
    if (description != null && description!.trim().isNotEmpty)
      'description': description!.trim(),
    'settings': settings,
  };
}

class ProviderTestResult {
  const ProviderTestResult({
    required this.providerCode,
    required this.providerType,
    this.providerMessageId,
    this.rawResponse,
  });

  final String providerCode;
  final ProviderType providerType;
  final String? providerMessageId;
  final String? rawResponse;

  factory ProviderTestResult.fromJson(Map<String, dynamic> json) {
    return ProviderTestResult(
      providerCode: (json['providerCode'] ?? '').toString(),
      providerType: ProviderType.fromApi(json['providerType'] as String?),
      providerMessageId: json['providerMessageId'] as String?,
      rawResponse: json['rawResponse'] as String?,
    );
  }
}

DateTime? _parseInstant(Object? value) {
  if (value is String && value.isNotEmpty) {
    return DateTime.tryParse(value)?.toLocal();
  }
  return null;
}
