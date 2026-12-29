import 'dart:convert';

import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:rss_notification_engine_web/app.dart';
import 'package:rss_notification_engine_web/core/api/notification_api_client.dart';
import 'package:rss_notification_engine_web/core/models/notification_models.dart';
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
                'settings': {
                  'from': 'no-reply@rss.local',
                  'apiKey': '****1234',
                },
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

  testWidgets(
    'renders dashboard, switches theme, and navigates between views',
    (tester) async {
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
      expect(
        find.text('Hub Assíncrono de Notificações Multi-Canal'),
        findsOneWidget,
      );
      expect(find.text('Swagger API'), findsNWidgets(2));
      expect(find.text('7'), findsOneWidget);
      expect(find.text('v0.1.4'), findsOneWidget);

      await tester.tap(find.byTooltip('Alternar para tema claro'));
      await tester.pumpAndSettle();
      expect(settings.isDarkMode, isFalse);
      expect(find.byTooltip('Alternar para tema escuro'), findsOneWidget);

      await tester.tap(find.byKey(const Key('lang-toggle-button')));
      await tester.pumpAndSettle();
      expect(
        find.text('Asynchronous Multi-Channel Notification Hub'),
        findsOneWidget,
      );
      expect(find.text('Providers'), findsOneWidget);
      expect(find.text('Send'), findsOneWidget);
      expect(find.text('History'), findsOneWidget);

      await tester.tap(find.byKey(const Key('lang-toggle-button')));
      await tester.pumpAndSettle();
      expect(
        find.text('Hub Assíncrono de Notificações Multi-Canal'),
        findsOneWidget,
      );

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
    },
  );

  testWidgets(
    'hides provider mutations/keys and shows SMS Mock notice in read-only mode',
    (tester) async {
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      final mockHttp = MockClient((request) async {
        final path = request.url.path;
        if (path == '/v1/notifications/stats') {
          return http.Response(
            jsonEncode({
              'total': 2,
              'byStatus': {'SENT': 2},
              'byChannel': {'EMAIL': 1, 'SMS': 1},
              'byProvider': {'resend-prod': 1, 'sms-mock': 1},
              'sentLast24Hours': 2,
              'failedLast24Hours': 0,
            }),
            200,
          );
        }
        if (path == '/v1/providers/catalog') {
          return http.Response.bytes(
            utf8.encode(
              jsonEncode({
                'providersReadOnly': true,
                'channels': [
                  {
                    'channel': 'EMAIL',
                    'displayName': 'E-mail',
                    'description': 'Envio de e-mails',
                    'subjectSupported': true,
                    'attachmentsSupported': true,
                  },
                  {
                    'channel': 'SMS',
                    'displayName': 'SMS',
                    'description': 'Mensagens SMS',
                    'subjectSupported': false,
                    'attachmentsSupported': false,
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
                  {
                    'type': 'MOCK',
                    'displayName': 'Provedor Mock',
                    'supportedChannels': ['EMAIL', 'SMS', 'WHATSAPP', 'PUSH'],
                    'freeTierInfo': 'Simulador local',
                    'selfHostedCapable': true,
                    'webhookSupported': false,
                    'requiredSettings': [],
                    'optionalSettings': [],
                    'secretSettings': [],
                  },
                ],
              }),
            ),
            200,
            headers: {'content-type': 'application/json; charset=utf-8'},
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
                  'settings': {},
                },
                {
                  'id': '22222222-2222-2222-2222-222222222222',
                  'code': 'sms-mock',
                  'name': 'Mock SMS (Demonstração)',
                  'channel': 'SMS',
                  'type': 'MOCK',
                  'enabled': true,
                  'priority': 10,
                  'settings': {},
                },
              ]),
            ),
            200,
            headers: {'content-type': 'application/json; charset=utf-8'},
          );
        }
        return http.Response('{}', 200);
      });

      final settings = AppSettingsController();
      final apiClient = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: mockHttp,
      );

      await tester.pumpWidget(
        RssNotificationEngineApp(
          settings: settings,
          apiClient: apiClient,
          checkHealthOnStart: false,
        ),
      );
      await tester.pumpAndSettle();

      await tester.tap(find.text('Provedores'));
      await tester.pumpAndSettle();

      expect(find.textContaining('Modo demonstração (GitHub)'), findsOneWidget);
      expect(find.text('Novo Provedor'), findsNothing);
      expect(find.text('Editar'), findsNothing);
      expect(find.text('Excluir'), findsNothing);
      expect(find.byType(Switch), findsNothing);
      expect(
        find.text('Chaves e configurações ocultas no modo demonstração'),
        findsNWidgets(2),
      );
      expect(
        find.textContaining(
          'SMS real indisponível: não existe provedor 100% gratuito',
        ),
        findsOneWidget,
      );

      await tester.tap(find.text('Enviar'));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(ChoiceChip, 'SMS'));
      await tester.pumpAndSettle();
      expect(
        find.textContaining(
          'Envio real de SMS indisponível nesta demonstração',
        ),
        findsOneWidget,
      );
    },
  );

  testWidgets('attaches files on Send page and includes them in payload', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1440, 1100);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    Map<String, dynamic>? sentPayload;

    final mockHttp = MockClient((request) async {
      final path = request.url.path;
      if (path == '/v1/notifications/stats') {
        return http.Response(
          jsonEncode({
            'total': 0,
            'byStatus': {},
            'byChannel': {},
            'byProvider': {},
            'sentLast24Hours': 0,
            'failedLast24Hours': 0,
          }),
          200,
        );
      }
      if (path == '/v1/providers/catalog') {
        return http.Response.bytes(
          utf8.encode(
            jsonEncode({
              'providersReadOnly': false,
              'channels': [
                {
                  'channel': 'EMAIL',
                  'displayName': 'E-mail',
                  'description': 'Envio de e-mails',
                  'subjectSupported': true,
                  'attachmentsSupported': true,
                },
                {
                  'channel': 'SMS',
                  'displayName': 'SMS',
                  'description': 'Mensagens SMS',
                  'subjectSupported': false,
                  'attachmentsSupported': false,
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
                  'attachmentsSupported': true,
                  'requiredSettings': ['apiKey', 'from'],
                  'optionalSettings': ['baseUrl', 'webhookSecret'],
                  'secretSettings': ['apiKey', 'webhookSecret'],
                },
              ],
            }),
          ),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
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
                'settings': {},
              },
            ]),
          ),
          200,
          headers: {'content-type': 'application/json; charset=utf-8'},
        );
      }
      if (path == '/v1/notifications' && request.method == 'POST') {
        sentPayload = jsonDecode(request.body) as Map<String, dynamic>;
        return http.Response(
          jsonEncode({
            'id': '33333333-3333-3333-3333-333333333333',
            'sendId': '44444444-4444-4444-4444-444444444444',
            'channel': 'EMAIL',
            'destination': 'destinatario@exemplo.com',
            'status': 'QUEUED',
          }),
          202,
        );
      }
      return http.Response('{}', 200);
    });

    final settings = AppSettingsController();
    final apiClient = NotificationApiClient(
      baseUrlProvider: () => 'http://localhost:8080',
      apiKeyProvider: () => '',
      httpClient: mockHttp,
    );

    await tester.pumpWidget(
      RssNotificationEngineApp(
        settings: settings,
        apiClient: apiClient,
        checkHealthOnStart: false,
        filePickerOverride: () async => [
          NotificationAttachmentPayload(
            filename: 'comprovante.pdf',
            contentType: 'application/pdf',
            contentBase64: base64Encode(utf8.encode('pdf-demo')),
            sizeBytes: 8,
          ),
        ],
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('Enviar'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Preencher exemplo'));
    await tester.pumpAndSettle();

    await tester.ensureVisible(find.text('Anexar arquivos'));
    await tester.tap(find.text('Anexar arquivos'));
    await tester.pumpAndSettle();

    expect(find.textContaining('comprovante.pdf'), findsOneWidget);

    await tester.ensureVisible(find.text('Enfileirar Notificação'));
    await tester.tap(find.text('Enfileirar Notificação'));
    await tester.pumpAndSettle();

    expect(sentPayload, isNotNull);
    final attachments =
        (sentPayload!['content'] as Map<String, dynamic>)['attachments']
            as List<dynamic>;
    expect(attachments, hasLength(1));
    expect((attachments.first as Map)['filename'], 'comprovante.pdf');

    // Adding a second recipient via comma creates a second InputChip and switches to batch
    await tester.ensureVisible(find.byType(InputChip));
    expect(
      find.widgetWithText(InputChip, 'destinatario@exemplo.com'),
      findsOneWidget,
    );
    final recipientField = find.byKey(const Key('destination-chip-input'));
    await tester.enterText(recipientField, 'segundo@exemplo.com,');
    await tester.pumpAndSettle();
    expect(
      find.widgetWithText(InputChip, 'segundo@exemplo.com'),
      findsOneWidget,
    );
    expect(find.text('Enfileirar (2 destinatários)'), findsOneWidget);

    await tester.ensureVisible(find.widgetWithText(ChoiceChip, 'SMS'));
    await tester.tap(find.widgetWithText(ChoiceChip, 'SMS'));
    await tester.pumpAndSettle();
    expect(find.textContaining('comprovante.pdf'), findsNothing);
    expect(
      find.text('O canal SMS não suporta envio de arquivos anexos.'),
      findsOneWidget,
    );
  });
}
