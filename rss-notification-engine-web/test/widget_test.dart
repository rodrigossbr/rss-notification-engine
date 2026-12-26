import 'dart:convert';

import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:rss_notification_engine_web/app.dart';
import 'package:rss_notification_engine_web/core/api/notification_api_client.dart';
import 'package:rss_notification_engine_web/core/state/app_settings_controller.dart';

void main() {
  NotificationApiClient buildFakeApiClient() {
    final mockHttp = MockClient((request) async {
      final path = request.url.path;
      if (path == '/actuator/health') {
        return http.Response(jsonEncode({'status': 'UP'}), 200);
      }
      if (path == '/v1/notifications/stats') {
        return http.Response(
          jsonEncode({
            'total': 7,
            'byStatus': {'SENT': 6, 'DLQ': 1},
            'byChannel': {'EMAIL': 5, 'PUSH': 2},
            'byProvider': {'smtp-mailpit': 5, 'ntfy-local': 2},
            'sentLast24Hours': 6,
            'failedLast24Hours': 1,
          }),
          200,
        );
      }
      if (path == '/v1/providers/catalog') {
        return http.Response(
          jsonEncode({
            'channels': [
              {
                'channel': 'EMAIL',
                'displayName': 'E-mail',
                'description': 'Envio de e-mails',
                'subjectSupported': true,
                'attachmentsSupported': true,
              },
            ],
            'providerTypes': [
              {
                'type': 'RESEND',
                'displayName': 'Resend Email API',
                'supportedChannels': ['EMAIL'],
                'freeTierInfo': '3.000/mês grátis',
                'selfHostedCapable': false,
                'webhookSupported': true,
                'requiredSettings': ['apiKey', 'from'],
                'optionalSettings': ['baseUrl', 'webhookSecret'],
                'secretSettings': ['apiKey', 'webhookSecret'],
              },
            ],
          }),
          200,
        );
      }
      if (path == '/v1/providers') {
        return http.Response.bytes(
          utf8.encode(
            jsonEncode([
              {
                'id': '11111111-1111-1111-1111-111111111111',
                'code': 'resend-prod',
                'name': 'Resend Produção',
                'channel': 'EMAIL',
                'type': 'RESEND',
                'enabled': true,
                'priority': 10,
                'settings': {'from': 'no-reply@rss.local', 'apiKey': '****1234'},
              },
            ]),
          ),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      if (path == '/v1/notifications') {
        return http.Response(
          jsonEncode({
            'content': [],
            'page': {
              'size': 15,
              'number': 0,
              'totalElements': 0,
              'totalPages': 0,
            },
          }),
          200,
        );
      }
      return http.Response('{}', 200);
    });

    return NotificationApiClient(
      baseUrlProvider: () => 'http://localhost:8080',
      apiKeyProvider: () => '',
      httpClient: mockHttp,
    );
  }

  testWidgets('renders dashboard, switches theme, and navigates between views', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1440, 900);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    final settings = AppSettingsController();
    final apiClient = buildFakeApiClient();

    await tester.pumpWidget(
      RssNotificationEngineApp(
        settings: settings,
        apiClient: apiClient,
        checkHealthOnStart: false,
      ),
    );
    await tester.pumpAndSettle();

    expect(settings.isDarkMode, isTrue);
    expect(find.text('Hub Assíncrono de Notificações Multi-Canal'), findsOneWidget);
    expect(find.text('7'), findsOneWidget);
    expect(find.text('v0.1.0'), findsOneWidget);

    await tester.tap(find.byTooltip('Alternar para tema claro'));
    await tester.pumpAndSettle();
    expect(settings.isDarkMode, isFalse);

    await tester.tap(find.text('Provedores'));
    await tester.pumpAndSettle();
    expect(find.text('Resend Produção'), findsOneWidget);
    expect(
      find.text('Webhook: http://localhost:8080/v1/webhooks/resend-prod'),
      findsOneWidget,
    );

    await tester.tap(find.text('Enviar'));
    await tester.pumpAndSettle();
    expect(find.text('Enfileirar Notificação'), findsOneWidget);

    await tester.tap(find.text('Histórico'));
    await tester.pumpAndSettle();
    expect(find.text('Nenhum log encontrado'), findsOneWidget);
  });
}
