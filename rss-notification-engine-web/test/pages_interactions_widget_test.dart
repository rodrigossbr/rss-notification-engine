import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:material_ui/material_ui.dart';
import 'package:rss_notification_engine_web/app.dart';
import 'package:rss_notification_engine_web/core/api/notification_api_client.dart';
import 'package:rss_notification_engine_web/core/models/enums.dart';
import 'package:rss_notification_engine_web/core/models/notification_models.dart';
import 'package:rss_notification_engine_web/core/models/provider_models.dart';
import 'package:rss_notification_engine_web/core/state/app_settings_controller.dart';
import 'package:rss_notification_engine_web/core/theme/app_theme.dart';
import 'package:rss_notification_engine_web/features/providers/provider_form_dialog.dart';
import 'package:rss_notification_engine_web/features/providers/providers_page.dart';
import 'package:rss_notification_engine_web/features/send/send_notification_page.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  Map<String, dynamic> catalogJson() => {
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
        'channel': 'PUSH',
        'displayName': 'Push',
        'description': 'Push',
        'subjectSupported': true,
        'attachmentsSupported': true,
      },
      {
        'channel': 'WHATSAPP',
        'displayName': 'WhatsApp',
        'description': 'WhatsApp',
        'subjectSupported': false,
        'attachmentsSupported': true,
      },
      {
        'channel': 'SMS',
        'displayName': 'SMS',
        'description': 'SMS',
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
      {
        'type': 'SMTP',
        'displayName': 'SMTP',
        'supportedChannels': ['EMAIL'],
        'freeTierInfo': 'Mailpit',
        'selfHostedCapable': true,
        'webhookSupported': false,
        'attachmentsSupported': true,
        'requiredSettings': ['host', 'port', 'from'],
        'optionalSettings': ['username', 'auth', 'starttls', 'ssl'],
        'secretSettings': ['password'],
      },
      {
        'type': 'NTFY',
        'displayName': 'ntfy Push',
        'supportedChannels': ['PUSH'],
        'freeTierInfo': 'Open-source',
        'selfHostedCapable': true,
        'webhookSupported': false,
        'attachmentsSupported': true,
        'requiredSettings': ['baseUrl'],
        'optionalSettings': ['defaultPriority', 'accessToken'],
        'secretSettings': ['accessToken'],
      },
      {
        'type': 'FCM',
        'displayName': 'Firebase Cloud Messaging',
        'supportedChannels': ['PUSH'],
        'freeTierInfo': 'Firebase',
        'selfHostedCapable': false,
        'webhookSupported': false,
        'attachmentsSupported': false,
        'requiredSettings': ['projectId', 'accessToken'],
        'optionalSettings': ['baseUrl'],
        'secretSettings': ['accessToken'],
      },
      {
        'type': 'META_WHATSAPP',
        'displayName': 'Meta WhatsApp',
        'supportedChannels': ['WHATSAPP'],
        'freeTierInfo': 'Sandbox Meta',
        'selfHostedCapable': false,
        'webhookSupported': true,
        'attachmentsSupported': true,
        'requiredSettings': ['phoneNumberId', 'accessToken'],
        'optionalSettings': [
          'apiVersion',
          'baseUrl',
          'webhookVerifyToken',
          'webhookSecret',
        ],
        'secretSettings': [
          'accessToken',
          'webhookVerifyToken',
          'webhookSecret',
        ],
      },
      {
        'type': 'EVOLUTION_API',
        'displayName': 'Evolution API',
        'supportedChannels': ['WHATSAPP'],
        'freeTierInfo': 'Self-hosted',
        'selfHostedCapable': true,
        'webhookSupported': true,
        'attachmentsSupported': true,
        'requiredSettings': ['baseUrl', 'instance', 'apiKey'],
        'optionalSettings': ['webhookSecret'],
        'secretSettings': ['apiKey', 'webhookSecret'],
      },
      {
        'type': 'TWILIO',
        'displayName': 'Twilio SMS',
        'supportedChannels': ['SMS'],
        'freeTierInfo': 'Trial',
        'selfHostedCapable': false,
        'webhookSupported': true,
        'attachmentsSupported': false,
        'requiredSettings': ['accountSid', 'authToken', 'fromNumber'],
        'optionalSettings': ['baseUrl', 'statusCallbackUrl'],
        'secretSettings': ['authToken'],
      },
      {
        'type': 'WEBHOOK',
        'displayName': 'Webhook HTTP',
        'supportedChannels': ['EMAIL', 'PUSH', 'WHATSAPP', 'SMS'],
        'freeTierInfo': 'Genérico',
        'selfHostedCapable': true,
        'webhookSupported': true,
        'attachmentsSupported': true,
        'requiredSettings': ['url'],
        'optionalSettings': ['authHeader', 'authValue', 'webhookSecret'],
        'secretSettings': ['authValue', 'webhookSecret'],
      },
    ],
  };

  testWidgets(
    'exercises SendNotificationPage batch send, channels, metadata, attachment validation & removal',
    (tester) async {
      tester.view.physicalSize = const Size(1440, 1200);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      var batchCalls = 0;
      var openedLogs = false;
      var failNext = false;

      final apiClient = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: MockClient((req) async {
          if (req.url.path == '/v1/providers/catalog') {
            return http.Response.bytes(
              utf8.encode(jsonEncode(catalogJson())),
              200,
              headers: {'content-type': 'application/json; charset=utf-8'},
            );
          }
          if (req.url.path == '/v1/providers') {
            return http.Response.bytes(
              utf8.encode(
                jsonEncode([
                  {
                    'id': '1',
                    'code': 'fcm-1',
                    'name': 'Firebase Push',
                    'channel': 'PUSH',
                    'type': 'FCM',
                    'enabled': true,
                    'priority': 10,
                    'settings': {},
                  },
                  {
                    'id': '2',
                    'code': 'resend-1',
                    'name': 'Resend',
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
          if (req.url.path == '/v1/notifications/batch') {
            if (failNext) {
              return http.Response('{"detail":"Falha no lote"}', 500);
            }
            batchCalls++;
            return http.Response(
              jsonEncode([
                {
                  'id': 'id-1',
                  'sendId': 's-1',
                  'channel': 'EMAIL',
                  'destination': 'a@b.com',
                  'status': 'QUEUED',
                },
                {
                  'id': 'id-2',
                  'sendId': 's-1',
                  'channel': 'EMAIL',
                  'destination': 'c@d.com',
                  'status': 'QUEUED',
                },
              ]),
              202,
            );
          }
          return http.Response('{}', 200);
        }),
      );

      await tester.pumpWidget(
        MaterialApp(
          theme: AppTheme.dark(),
          home: Scaffold(
            body: SendNotificationPage(
              apiClient: apiClient,
              onOpenLogs: () => openedLogs = true,
              filePickerOverride: () async => [
                const NotificationAttachmentPayload(
                  filename: 'vazio.txt',
                  contentType: 'text/plain',
                  contentBase64: '',
                  sizeBytes: 0,
                ),
                const NotificationAttachmentPayload(
                  filename: 'gigante.bin',
                  contentType: 'application/octet-stream',
                  contentBase64: 'YWJj',
                  sizeBytes: 6 * 1024 * 1024,
                ),
                const NotificationAttachmentPayload(
                  filename: 'foto.png',
                  contentType: 'image/png',
                  contentBase64: 'YWJj',
                  sizeBytes: 1024,
                ),
                const NotificationAttachmentPayload(
                  filename: 'video.mp4',
                  contentType: 'video/mp4',
                  contentBase64: 'YWJj',
                  sizeBytes: 1024,
                ),
                const NotificationAttachmentPayload(
                  filename: 'audio.mp3',
                  contentType: 'audio/mpeg',
                  contentBase64: 'YWJj',
                  sizeBytes: 1024,
                ),
                const NotificationAttachmentPayload(
                  filename: 'doc.txt',
                  contentType: 'text/plain',
                  contentBase64: 'YWJj',
                  sizeBytes: 1024,
                ),
              ],
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();

      // Test HTML switch + Push/WhatsApp/SMS examples + FCM unsupported attachments banner
      await tester.tap(find.text('Corpo em HTML'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Preencher exemplo'));
      await tester.pumpAndSettle();

      await tester.tap(find.widgetWithText(ChoiceChip, 'Push'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Preencher exemplo'));
      await tester.pumpAndSettle();
      expect(
        find.textContaining('não suporta upload direto de arquivos'),
        findsOneWidget,
      );

      await tester.tap(find.widgetWithText(ChoiceChip, 'WhatsApp'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Preencher exemplo'));
      await tester.pumpAndSettle();

      await tester.tap(find.widgetWithText(ChoiceChip, 'SMS'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Preencher exemplo'));
      await tester.pumpAndSettle();

      // Back to Email -> attach files, remove one, add & remove metadata, send batch
      await tester.tap(find.widgetWithText(ChoiceChip, 'E-mail'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Preencher exemplo'));
      await tester.pumpAndSettle();

      await tester.enterText(
        find.byKey(const Key('destination-chip-input')),
        'c@d.com',
      );
      await tester.tap(find.byTooltip('Adicionar destinatário'));
      await tester.pumpAndSettle();

      await tester.ensureVisible(find.text('Anexar arquivos'));
      await tester.tap(find.text('Anexar arquivos'));
      await tester.pumpAndSettle();
      expect(find.textContaining('foto.png'), findsOneWidget);

      await tester.tap(find.byIcon(Icons.close_rounded).first);
      await tester.pumpAndSettle();

      await tester.ensureVisible(find.text('Adicionar chave'));
      await tester.tap(find.text('Adicionar chave'));
      await tester.pumpAndSettle();
      await tester.enterText(
        find.widgetWithText(TextField, 'Chave'),
        'priority',
      );
      await tester.enterText(find.widgetWithText(TextField, 'Valor'), 'high');
      await tester.tap(find.byTooltip('Remover'));
      await tester.pumpAndSettle();

      // Trigger error first, then success
      failNext = true;
      await tester.ensureVisible(find.text('Enfileirar (2 destinatários)'));
      await tester.tap(find.text('Enfileirar (2 destinatários)'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Falha no lote'), findsOneWidget);

      failNext = false;
      await tester.drag(
        find.byType(SingleChildScrollView),
        const Offset(0, -300),
      );
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.text('Enfileirar (2 destinatários)'));
      await tester.tap(find.text('Enfileirar (2 destinatários)'));
      await tester.pumpAndSettle();
      expect(batchCalls, 1);
      expect(find.text('Aceito pela API (202 Accepted)'), findsOneWidget);

      await tester.ensureVisible(find.text('Acompanhar nos Logs'));
      await tester.tap(find.text('Acompanhar nos Logs'));
      expect(openedLogs, isTrue);

      // Clear chips
      await tester.ensureVisible(find.text('Limpar'));
      await tester.tap(find.text('Limpar'));
      await tester.pumpAndSettle();
    },
  );

  testWidgets(
    'exercises ProvidersPage toggle, filter, delete, and SettingsDialog from AppShell',
    (tester) async {
      tester.view.physicalSize = const Size(1440, 1000);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);
      SharedPreferences.setMockInitialValues({});

      var deleted = false;
      var toggled = false;

      final apiClient = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: MockClient((req) async {
          if (req.url.path == '/actuator/health') {
            return http.Response('{"status":"UP"}', 200);
          }
          if (req.url.path == '/v1/notifications/stats') {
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
          if (req.url.path == '/v1/providers/catalog') {
            return http.Response.bytes(
              utf8.encode(jsonEncode(catalogJson())),
              200,
              headers: {'content-type': 'application/json; charset=utf-8'},
            );
          }
          if (req.url.path == '/v1/providers' && req.method == 'GET') {
            if (deleted) return http.Response('[]', 200);
            return http.Response.bytes(
              utf8.encode(
                jsonEncode([
                  {
                    'id': '1',
                    'code': 'resend-1',
                    'name': 'Resend',
                    'channel': 'EMAIL',
                    'type': 'RESEND',
                    'enabled': !toggled,
                    'priority': 10,
                    'description': 'Provedor principal',
                    'settings': {'from': 'hi@rss.dev', 'apiKey': '****1234'},
                  },
                ]),
              ),
              200,
              headers: {'content-type': 'application/json; charset=utf-8'},
            );
          }
          if (req.url.path == '/v1/providers/resend-1/status') {
            toggled = true;
            return http.Response(
              jsonEncode({
                'id': '1',
                'code': 'resend-1',
                'name': 'Resend',
                'channel': 'EMAIL',
                'type': 'RESEND',
                'enabled': false,
                'priority': 10,
                'settings': {},
              }),
              200,
            );
          }
          if (req.url.path == '/v1/providers/resend-1' &&
              req.method == 'DELETE') {
            deleted = true;
            return http.Response('', 204);
          }
          return http.Response('{}', 200);
        }),
      );

      final settings = AppSettingsController();
      await tester.pumpWidget(
        RssNotificationEngineApp(
          settings: settings,
          apiClient: apiClient,
          checkHealthOnStart: true,
        ),
      );
      await tester.pumpAndSettle();

      // Open SettingsDialog via AppShell gear button & cancel
      await tester.tap(find.byTooltip('Configurar conexão da API'));
      await tester.pumpAndSettle();
      expect(find.text('Configurações de Conexão'), findsOneWidget);
      await tester.tap(find.text('Cancelar'));
      await tester.pumpAndSettle();

      // Navigate to ProvidersPage, toggle status, filter, delete
      await tester.tap(find.text('Provedores'));
      await tester.pumpAndSettle();
      expect(find.text('Resend'), findsOneWidget);

      await tester.tap(find.byType(Switch));
      await tester.pumpAndSettle();
      expect(toggled, isTrue);

      await tester.tap(find.widgetWithText(ChoiceChip, 'E-mail'));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(ChoiceChip, 'Todos os canais'));
      await tester.pumpAndSettle();

      await tester.tap(find.text('Excluir'));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(FilledButton, 'Excluir'));
      await tester.pumpAndSettle();
      expect(deleted, isTrue);
      expect(find.text('Nenhum provedor cadastrado'), findsOneWidget);

      // Also render ProviderFormDialog across channels to cover provider metadata
      final catalog = ProviderCatalogModel.fromJson(catalogJson());
      for (final cfg in [
        const ProviderConfigModel(
          id: '2',
          code: 'smtp-1',
          name: 'SMTP',
          channel: NotificationChannel.email,
          type: ProviderType.smtp,
          enabled: true,
          priority: 10,
          settings: {},
        ),
        const ProviderConfigModel(
          id: '3',
          code: 'ntfy-1',
          name: 'ntfy',
          channel: NotificationChannel.push,
          type: ProviderType.ntfy,
          enabled: true,
          priority: 10,
          settings: {},
        ),
        const ProviderConfigModel(
          id: '4',
          code: 'fcm-1',
          name: 'FCM',
          channel: NotificationChannel.push,
          type: ProviderType.fcm,
          enabled: true,
          priority: 10,
          settings: {},
        ),
        const ProviderConfigModel(
          id: '5',
          code: 'meta-1',
          name: 'Meta',
          channel: NotificationChannel.whatsapp,
          type: ProviderType.metaWhatsapp,
          enabled: true,
          priority: 10,
          settings: {},
        ),
        const ProviderConfigModel(
          id: '6',
          code: 'evo-1',
          name: 'Evolution',
          channel: NotificationChannel.whatsapp,
          type: ProviderType.evolutionApi,
          enabled: true,
          priority: 10,
          settings: {},
        ),
        const ProviderConfigModel(
          id: '7',
          code: 'tw-1',
          name: 'Twilio',
          channel: NotificationChannel.sms,
          type: ProviderType.twilio,
          enabled: true,
          priority: 10,
          settings: {},
        ),
        const ProviderConfigModel(
          id: '8',
          code: 'wh-1',
          name: 'Webhook',
          channel: NotificationChannel.email,
          type: ProviderType.webhook,
          enabled: true,
          priority: 10,
          settings: {},
        ),
      ]) {
        await tester.pumpWidget(
          MaterialApp(
            theme: AppTheme.light(),
            home: Scaffold(
              body: ProviderFormDialog(
                apiClient: apiClient,
                catalog: catalog,
                existing: cfg,
              ),
            ),
          ),
        );
        await tester.pumpAndSettle();
      }

      // Also render ProvidersPage error state
      final errClient = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: MockClient(
          (_) async => http.Response('{"detail":"Erro"}', 500),
        ),
      );
      await tester.pumpWidget(
        MaterialApp(
          theme: AppTheme.light(),
          home: Scaffold(body: ProvidersPage(apiClient: errClient)),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('Tentar novamente'), findsOneWidget);
    },
  );
}
