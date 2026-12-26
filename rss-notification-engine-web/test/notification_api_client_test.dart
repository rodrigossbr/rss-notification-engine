import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:rss_notification_engine_web/core/api/api_exception.dart';
import 'package:rss_notification_engine_web/core/api/notification_api_client.dart';
import 'package:rss_notification_engine_web/core/models/enums.dart';
import 'package:rss_notification_engine_web/core/models/notification_models.dart';

void main() {
  group('NotificationApiClient', () {
    test('parses stats and sends X-API-Key header when configured', () async {
      String? receivedApiKey;
      final mockClient = MockClient((request) async {
        receivedApiKey = request.headers['X-API-Key'];
        expect(request.url.toString(), 'http://localhost:8080/v1/notifications/stats');
        return http.Response(
          jsonEncode({
            'total': 12,
            'byStatus': {'SENT': 10, 'DLQ': 2},
            'byChannel': {'EMAIL': 8, 'PUSH': 4},
            'byProvider': {'smtp-mailpit': 8, 'ntfy-local': 4},
            'sentLast24Hours': 10,
            'failedLast24Hours': 2,
          }),
          200,
        );
      });

      final client = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080/',
        apiKeyProvider: () => 'secret-key-123',
        httpClient: mockClient,
      );

      final stats = await client.getStats();

      expect(receivedApiKey, 'secret-key-123');
      expect(stats.total, 12);
      expect(stats.sentLast24Hours, 10);
      expect(stats.byChannel['EMAIL'], 8);
    });

    test('sends notification with Idempotency-Key header', () async {
      String? idempotencyHeader;
      Map<String, dynamic>? sentBody;

      final mockClient = MockClient((request) async {
        idempotencyHeader = request.headers['Idempotency-Key'];
        sentBody = jsonDecode(request.body) as Map<String, dynamic>;
        return http.Response(
          jsonEncode({
            'id': '11111111-1111-1111-1111-111111111111',
            'sendId': '22222222-2222-2222-2222-222222222222',
            'channel': 'EMAIL',
            'destination': 'user@example.com',
            'status': 'QUEUED',
            'createdAt': '2026-12-23T22:00:00Z',
          }),
          202,
        );
      });

      final client = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: mockClient,
      );

      final accepted = await client.sendNotification(
        const NotificationSendPayload(
          destination: 'user@example.com',
          channel: NotificationChannel.email,
          subject: 'Hello',
          body: 'World',
          html: false,
          attachments: [
            NotificationAttachmentPayload(
              filename: 'fatura.pdf',
              contentType: 'application/pdf',
              contentBase64: 'cGRm',
              sizeBytes: 3,
            ),
          ],
        ),
        idempotencyKeyHeader: 'order-123',
      );

      expect(idempotencyHeader, 'order-123');
      expect(sentBody?['channel'], 'EMAIL');
      expect((sentBody?['content'] as Map)['body'], 'World');
      expect(
        (((sentBody?['content'] as Map)['attachments'] as List).first
            as Map)['filename'],
        'fatura.pdf',
      );
      expect(accepted.status, NotificationStatus.queued);
    });

    test('parses Spring PagedModel logs and RFC 7807 ProblemDetail errors', () async {
      final mockClient = MockClient((request) async {
        if (request.url.path == '/v1/notifications') {
          return http.Response(
            jsonEncode({
              'content': [
                {
                  'id': '11111111-1111-1111-1111-111111111111',
                  'sendId': '22222222-2222-2222-2222-222222222222',
                  'destination': 'user@example.com',
                  'channel': 'EMAIL',
                  'usedProvider': 'smtp-mailpit',
                  'subject': 'Test',
                  'body': 'Body',
                  'html': false,
                  'attachmentsCount': 1,
                  'attachments': [
                    {
                      'filename': 'fatura.pdf',
                      'contentType': 'application/pdf',
                      'sizeBytes': 2048,
                    },
                  ],
                  'metadata': {},
                  'status': 'DELIVERED',
                  'attemptCount': 1,
                  'maxAttempts': 3,
                  'attempts': [],
                  'webhookEvents': [
                    {
                      'providerCode': 'resend-prod',
                      'providerEvent': 'email.delivered',
                      'mappedStatus': 'DELIVERED',
                      'detail': 'OK',
                      'occurredAt': '2026-12-23T22:01:00Z',
                      'receivedAt': '2026-12-23T22:01:02Z',
                    },
                  ],
                  'createdAt': '2026-12-23T22:00:00Z',
                  'deliveredAt': '2026-12-23T22:01:00Z',
                },
              ],
              'page': {
                'size': 15,
                'number': 0,
                'totalElements': 1,
                'totalPages': 1,
              },
            }),
            200,
          );
        }

        return http.Response.bytes(
          utf8.encode(
            jsonEncode({
              'title': 'Validation failed',
              'status': 400,
              'detail': 'Payload inválido',
              'errors': {'destination': 'O destino é obrigatório'},
            }),
          ),
          400,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      });

      final client = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: mockClient,
      );

      final paged = await client.searchLogs(channel: NotificationChannel.email);
      expect(paged.totalElements, 1);
      expect(paged.content.first.usedProvider, 'smtp-mailpit');
      expect(paged.content.first.status, NotificationStatus.delivered);
      expect(paged.content.first.webhookEvents, hasLength(1));
      expect(paged.content.first.attachmentsCount, 1);
      expect(paged.content.first.attachments.first.filename, 'fatura.pdf');
      expect(paged.content.first.attachments.first.sizeBytes, 2048);
      expect(paged.content.first.deliveredAt, isNotNull);

      expect(
        () => client.deleteProvider('missing'),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'statusCode', 400)
              .having(
                (e) => e.message,
                'message',
                contains('O destino é obrigatório'),
              ),
        ),
      );
    });
  });
}
