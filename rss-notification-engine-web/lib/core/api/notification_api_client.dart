import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config/app_config.dart';
import '../models/enums.dart';
import '../models/notification_models.dart';
import '../models/provider_models.dart';
import 'api_exception.dart';

class NotificationApiClient {
  NotificationApiClient({
    required this.baseUrlProvider,
    required this.apiKeyProvider,
    http.Client? httpClient,
  }) : _http = httpClient ?? http.Client();

  final String Function() baseUrlProvider;
  final String Function() apiKeyProvider;
  final http.Client _http;

  String get _baseUrl {
    final raw = baseUrlProvider().trim();
    return raw.endsWith('/') ? raw.substring(0, raw.length - 1) : raw;
  }

  Map<String, String> _headers({Map<String, String>? extra}) {
    final apiKey = apiKeyProvider().trim();
    return {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
      if (apiKey.isNotEmpty) AppConfig.apiKeyHeader: apiKey,
      ...?extra,
    };
  }

  Uri _uri(String path, [Map<String, String>? query]) {
    final uri = Uri.parse('$_baseUrl$path');
    if (query == null || query.isEmpty) return uri;
    return uri.replace(queryParameters: query);
  }

  Future<bool> checkHealth() async {
    try {
      final response = await _http
          .get(
            _uri('/actuator/health'),
            headers: const {'Accept': 'application/json'},
          )
          .timeout(const Duration(seconds: 6));
      return response.statusCode >= 200 && response.statusCode < 300;
    } catch (_) {
      return false;
    }
  }

  // --- Notifications ---

  Future<NotificationStatsModel> getStats() async {
    final json = await _sendJson(
      () => _http.get(_uri('/v1/notifications/stats'), headers: _headers()),
    );
    return NotificationStatsModel.fromJson(json as Map<String, dynamic>);
  }

  Future<NotificationAccepted> sendNotification(
    NotificationSendPayload payload, {
    String? idempotencyKeyHeader,
  }) async {
    final extraHeaders = <String, String>{};
    if (idempotencyKeyHeader != null &&
        idempotencyKeyHeader.trim().isNotEmpty) {
      extraHeaders['Idempotency-Key'] = idempotencyKeyHeader.trim();
    }
    final json = await _sendJson(
      () => _http.post(
        _uri('/v1/notifications'),
        headers: _headers(extra: extraHeaders),
        body: jsonEncode(payload.toJson()),
      ),
    );
    return NotificationAccepted.fromJson(json as Map<String, dynamic>);
  }

  Future<List<NotificationAccepted>> sendBatch(
    List<NotificationSendPayload> payloads,
  ) async {
    final json = await _sendJson(
      () => _http.post(
        _uri('/v1/notifications/batch'),
        headers: _headers(),
        body: jsonEncode({
          'notifications': payloads.map((p) => p.toJson()).toList(),
        }),
      ),
    );
    final list = json as List<dynamic>;
    return list
        .whereType<Map<String, dynamic>>()
        .map(NotificationAccepted.fromJson)
        .toList();
  }

  Future<PagedResponse<NotificationLogModel>> searchLogs({
    NotificationChannel? channel,
    NotificationStatus? status,
    String? destination,
    String? sendId,
    String? providerCode,
    int page = 0,
    int size = 15,
  }) async {
    final query = <String, String>{
      'page': page.toString(),
      'size': size.toString(),
      'sort': 'createdAt,desc',
      if (channel != null) 'channel': channel.apiValue,
      if (status != null) 'status': status.apiValue,
      if (destination != null && destination.trim().isNotEmpty)
        'destination': destination.trim(),
      if (sendId != null && sendId.trim().isNotEmpty) 'sendId': sendId.trim(),
      if (providerCode != null && providerCode.trim().isNotEmpty)
        'providerCode': providerCode.trim(),
    };

    final json = await _sendJson(
      () => _http.get(_uri('/v1/notifications', query), headers: _headers()),
    );
    return PagedResponse.fromJson(
      json as Map<String, dynamic>,
      NotificationLogModel.fromJson,
    );
  }

  Future<NotificationLogModel> getLogById(String id) async {
    final json = await _sendJson(
      () => _http.get(_uri('/v1/notifications/$id'), headers: _headers()),
    );
    return NotificationLogModel.fromJson(json as Map<String, dynamic>);
  }

  Future<NotificationAccepted> replayNotification(
    String id, {
    String? overrideProviderCode,
  }) async {
    final body =
        overrideProviderCode != null && overrideProviderCode.trim().isNotEmpty
        ? jsonEncode({'overrideProviderCode': overrideProviderCode.trim()})
        : jsonEncode(<String, dynamic>{});

    final json = await _sendJson(
      () => _http.post(
        _uri('/v1/notifications/$id/replay'),
        headers: _headers(),
        body: body,
      ),
    );
    return NotificationAccepted.fromJson(json as Map<String, dynamic>);
  }

  // --- Providers ---

  Future<ProviderCatalogModel> getProviderCatalog() async {
    final json = await _sendJson(
      () => _http.get(_uri('/v1/providers/catalog'), headers: _headers()),
    );
    return ProviderCatalogModel.fromJson(json as Map<String, dynamic>);
  }

  Future<List<ProviderConfigModel>> listProviders({
    NotificationChannel? channel,
  }) async {
    final query = channel != null ? {'channel': channel.apiValue} : null;
    final json = await _sendJson(
      () => _http.get(_uri('/v1/providers', query), headers: _headers()),
    );
    final list = json as List<dynamic>;
    return list
        .whereType<Map<String, dynamic>>()
        .map(ProviderConfigModel.fromJson)
        .toList();
  }

  Future<ProviderConfigModel> createProvider(
    ProviderUpsertPayload payload,
  ) async {
    final json = await _sendJson(
      () => _http.post(
        _uri('/v1/providers'),
        headers: _headers(),
        body: jsonEncode(payload.toJson()),
      ),
    );
    return ProviderConfigModel.fromJson(json as Map<String, dynamic>);
  }

  Future<ProviderConfigModel> updateProvider(
    String code,
    ProviderUpsertPayload payload,
  ) async {
    final json = await _sendJson(
      () => _http.put(
        _uri('/v1/providers/$code'),
        headers: _headers(),
        body: jsonEncode(payload.toJson()),
      ),
    );
    return ProviderConfigModel.fromJson(json as Map<String, dynamic>);
  }

  Future<ProviderConfigModel> toggleProviderStatus(
    String code,
    bool enabled,
  ) async {
    final json = await _sendJson(
      () => _http.patch(
        _uri('/v1/providers/$code/status'),
        headers: _headers(),
        body: jsonEncode({'enabled': enabled}),
      ),
    );
    return ProviderConfigModel.fromJson(json as Map<String, dynamic>);
  }

  Future<void> deleteProvider(String code) async {
    await _sendVoid(
      () => _http.delete(_uri('/v1/providers/$code'), headers: _headers()),
    );
  }

  Future<ProviderTestResult> testProvider({
    required String code,
    required String destination,
    String? subject,
    required String message,
  }) async {
    final json = await _sendJson(
      () => _http.post(
        _uri('/v1/providers/$code/test'),
        headers: _headers(),
        body: jsonEncode({
          'destination': destination.trim(),
          if (subject != null && subject.trim().isNotEmpty)
            'subject': subject.trim(),
          'message': message,
        }),
      ),
    );
    return ProviderTestResult.fromJson(json as Map<String, dynamic>);
  }

  Future<dynamic> _sendJson(Future<http.Response> Function() request) async {
    try {
      final response = await request().timeout(const Duration(seconds: 15));
      if (response.statusCode >= 200 && response.statusCode < 300) {
        if (response.bodyBytes.isEmpty) return null;
        return jsonDecode(
          utf8.decode(response.bodyBytes, allowMalformed: true),
        );
      }
      throw ApiException.fromResponse(
        response.statusCode,
        utf8.decode(response.bodyBytes, allowMalformed: true),
      );
    } on ApiException {
      rethrow;
    } catch (ex) {
      throw ApiException(
        message: 'Falha de conexão com a API ($_baseUrl): $ex',
      );
    }
  }

  Future<void> _sendVoid(Future<http.Response> Function() request) async {
    try {
      final response = await request().timeout(const Duration(seconds: 15));
      if (response.statusCode >= 200 && response.statusCode < 300) {
        return;
      }
      throw ApiException.fromResponse(
        response.statusCode,
        utf8.decode(response.bodyBytes, allowMalformed: true),
      );
    } on ApiException {
      rethrow;
    } catch (ex) {
      throw ApiException(
        message: 'Falha de conexão com a API ($_baseUrl): $ex',
      );
    }
  }
}
