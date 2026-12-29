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
import 'package:rss_notification_engine_web/features/logs/log_detail_dialog.dart';
import 'package:rss_notification_engine_web/features/providers/provider_form_dialog.dart';
import 'package:rss_notification_engine_web/features/providers/provider_test_dialog.dart';
import 'package:rss_notification_engine_web/features/settings/settings_dialog.dart';
import 'package:rss_notification_engine_web/shared/widgets/feedback_banner.dart';
import 'package:rss_notification_engine_web/shared/widgets/status_badge.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  ProviderCatalogModel fullCatalog() {
    return ProviderCatalogModel.fromJson({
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
          'freeTierInfo': 'Mailpit / Brevo',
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
          'freeTierInfo': 'Firebase grátis',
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
    });
  }

  testWidgets(
    'renders all StatusBadge, ChannelBadge, FeedbackBanner, and EmptyStateView variants in dark & light themes',
    (tester) async {
      var actionTapped = false;
      for (final theme in [AppTheme.dark(), AppTheme.light()]) {
        await tester.pumpWidget(
          MaterialApp(
            theme: theme,
            home: Scaffold(
              body: SingleChildScrollView(
                child: Column(
                  children: [
                    Wrap(
                      children: NotificationStatus.values
                          .map((s) => StatusBadge(status: s))
                          .toList(),
                    ),
                    Wrap(
                      children: NotificationChannel.values
                          .map((c) => ChannelBadge(channel: c))
                          .toList(),
                    ),
                    FeedbackBanner(
                      message: 'Erro teste',
                      isError: true,
                      actionLabel: 'Recarregar',
                      onAction: () => actionTapped = true,
                    ),
                    EmptyStateView(
                      icon: Icons.inbox_outlined,
                      title: 'Vazio',
                      subtitle: 'Sem dados',
                      action: FilledButton(
                        onPressed: () {},
                        child: const Text('Ação'),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        );
        await tester.pumpAndSettle();
      }

      await tester.tap(find.text('Recarregar'));
      expect(actionTapped, isTrue);
    },
  );

  testWidgets(
    'opens SettingsDialog, toggles key visibility, restores defaults, and saves',
    (tester) async {
      SharedPreferences.setMockInitialValues({});
      final settings = AppSettingsController();
      final apiClient = NotificationApiClient(
        baseUrlProvider: () => settings.apiBaseUrl,
        apiKeyProvider: () => settings.apiKey,
        httpClient: MockClient(
          (_) async => http.Response('{"status":"UP"}', 200),
        ),
      );

      await tester.pumpWidget(
        MaterialApp(
          theme: AppTheme.dark(),
          home: Scaffold(
            body: Builder(
              builder: (ctx) => FilledButton(
                onPressed: () => showDialog<bool>(
                  context: ctx,
                  builder: (_) =>
                      SettingsDialog(settings: settings, apiClient: apiClient),
                ),
                child: const Text('Abrir Config'),
              ),
            ),
          ),
        ),
      );

      await tester.tap(find.text('Abrir Config'));
      await tester.pumpAndSettle();
      expect(find.text('Configurações de Conexão'), findsOneWidget);

      await tester.tap(find.byTooltip('Mostrar'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Restaurar padrão'));
      await tester.pumpAndSettle();

      await tester.tap(find.text('Salvar'));
      await tester.pumpAndSettle();
      expect(settings.apiOnline, isTrue);
    },
  );

  testWidgets(
    'creates and edits providers in ProviderFormDialog and runs ProviderTestDialog',
    (tester) async {
      tester.view.physicalSize = const Size(1440, 1000);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      var createCalls = 0;
      var updateCalls = 0;

      final apiClient = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: MockClient((req) async {
          if (req.url.path == '/v1/providers' && req.method == 'POST') {
            createCalls++;
            return http.Response(
              jsonEncode({
                'id': '1',
                'code': 'resend-new',
                'name': 'Resend Novo',
                'channel': 'EMAIL',
                'type': 'RESEND',
                'enabled': true,
                'priority': 10,
                'settings': {},
              }),
              201,
            );
          }
          if (req.url.path == '/v1/providers/resend-new' &&
              req.method == 'PUT') {
            updateCalls++;
            return http.Response(
              jsonEncode({
                'id': '1',
                'code': 'resend-new',
                'name': 'Resend Editado',
                'channel': 'EMAIL',
                'type': 'RESEND',
                'enabled': true,
                'priority': 10,
                'settings': {},
              }),
              200,
            );
          }
          if (req.url.path == '/v1/providers/resend-new/test') {
            return http.Response(
              jsonEncode({
                'providerCode': 'resend-new',
                'providerType': 'RESEND',
                'providerMessageId': 're_ok_1',
                'rawResponse': 'Accepted',
              }),
              200,
            );
          }
          return http.Response('{}', 200);
        }),
      );

      final catalog = fullCatalog();

      await tester.pumpWidget(
        MaterialApp(
          theme: AppTheme.dark(),
          home: Scaffold(
            body: Builder(
              builder: (ctx) => Column(
                children: [
                  FilledButton(
                    onPressed: () => showDialog<ProviderConfigModel>(
                      context: ctx,
                      builder: (_) => ProviderFormDialog(
                        apiClient: apiClient,
                        catalog: catalog,
                      ),
                    ),
                    child: const Text('Criar'),
                  ),
                  FilledButton(
                    onPressed: () => showDialog<ProviderConfigModel>(
                      context: ctx,
                      builder: (_) => ProviderFormDialog(
                        apiClient: apiClient,
                        catalog: catalog,
                        existing: const ProviderConfigModel(
                          id: '1',
                          code: 'resend-new',
                          name: 'Resend Novo',
                          channel: NotificationChannel.email,
                          type: ProviderType.resend,
                          enabled: true,
                          priority: 10,
                          settings: {
                            'apiKey': '****1234',
                            'from': 'no-reply@rss.dev',
                            'customKey': 'customVal',
                          },
                        ),
                      ),
                    ),
                    child: const Text('EditarExistente'),
                  ),
                  FilledButton(
                    onPressed: () => showDialog<void>(
                      context: ctx,
                      builder: (_) => ProviderTestDialog(
                        apiClient: apiClient,
                        provider: const ProviderConfigModel(
                          id: '1',
                          code: 'resend-new',
                          name: 'Resend Novo',
                          channel: NotificationChannel.email,
                          type: ProviderType.resend,
                          enabled: true,
                          priority: 10,
                          settings: {},
                        ),
                      ),
                    ),
                    child: const Text('Testar'),
                  ),
                ],
              ),
            ),
          ),
        ),
      );

      // 1. Create provider
      await tester.tap(find.text('Criar'));
      await tester.pumpAndSettle();
      await tester.enterText(
        find.widgetWithText(TextFormField, 'Código único *'),
        'resend-new',
      );
      await tester.enterText(
        find.widgetWithText(TextFormField, 'Nome amigável *'),
        'Resend Novo',
      );
      await tester.enterText(
        find.widgetWithText(TextFormField, 'apiKey * • criptografado'),
        're_123456',
      );
      await tester.enterText(
        find.widgetWithText(TextFormField, 'from *'),
        'onboarding@resend.dev',
      );
      await tester.ensureVisible(find.text('Campo extra'));
      await tester.tap(find.text('Campo extra'));
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.byTooltip('Remover campo'));
      await tester.tap(find.byTooltip('Remover campo'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Cadastrar'));
      await tester.pumpAndSettle();
      expect(createCalls, 1);

      // 2. Edit existing provider
      await tester.tap(find.text('EditarExistente'));
      await tester.pumpAndSettle();
      expect(find.text('Editar Provedor'), findsOneWidget);
      await tester.tap(find.text('Atualizar'));
      await tester.pumpAndSettle();
      expect(updateCalls, 1);

      // 3. Test provider dialog
      await tester.tap(find.text('Testar'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Disparar Teste'));
      await tester.pumpAndSettle();
      expect(find.text('Envio de teste bem-sucedido!'), findsOneWidget);
      expect(find.text('Message ID: re_ok_1'), findsOneWidget);
      await tester.tap(find.text('Fechar'));
      await tester.pumpAndSettle();
    },
  );

  testWidgets(
    'displays LogDetailDialog with attempts, webhooks, attachments and triggers Replay',
    (tester) async {
      tester.view.physicalSize = const Size(1440, 1000);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      var replayed = false;
      final apiClient = NotificationApiClient(
        baseUrlProvider: () => 'http://localhost:8080',
        apiKeyProvider: () => '',
        httpClient: MockClient((req) async {
          if (req.url.path == '/v1/notifications/log-1/replay') {
            replayed = true;
            return http.Response(
              jsonEncode({
                'id': 'log-1',
                'sendId': 'send-1',
                'channel': 'EMAIL',
                'destination': 'user@test.com',
                'status': 'QUEUED',
              }),
              202,
            );
          }
          return http.Response('{}', 200);
        }),
      );

      final log = NotificationLogModel(
        id: 'log-1',
        sendId: 'send-1',
        idempotencyKey: 'idem-1',
        destination: 'user@test.com',
        channel: NotificationChannel.email,
        requestedProvider: 'resend-1',
        usedProvider: 'resend-1',
        subject: 'Fatura',
        body: 'Segue fatura em anexo',
        html: false,
        attachmentsCount: 1,
        attachments: const [
          AttachmentSummaryModel(
            filename: 'fatura.pdf',
            contentType: 'application/pdf',
            sizeBytes: 4096,
          ),
        ],
        metadata: const {},
        status: NotificationStatus.dlq,
        attemptCount: 3,
        maxAttempts: 3,
        lastError: 'SMTP timeout',
        providerMessageId: 're_99',
        attempts: [
          DeliveryAttemptModel(
            attemptNumber: 1,
            providerCode: 'resend-1',
            providerType: ProviderType.resend,
            success: false,
            errorMessage: 'Timeout',
            durationMs: 250,
            attemptedAt: DateTime(2026, 12, 25, 10, 0),
          ),
        ],
        webhookEvents: [
          WebhookEventModel(
            providerCode: 'resend-1',
            providerEvent: 'email.bounced',
            mappedStatus: NotificationStatus.bounced,
            detail: 'Mailbox full',
            receivedAt: DateTime(2026, 12, 25, 10, 1),
          ),
        ],
        createdAt: DateTime(2026, 12, 25, 10, 0),
        sentAt: DateTime(2026, 12, 25, 10, 0),
        deliveredAt: DateTime(2026, 12, 25, 10, 1),
        readAt: DateTime(2026, 12, 25, 10, 2),
      );

      await tester.pumpWidget(
        MaterialApp(
          theme: AppTheme.dark(),
          home: Scaffold(
            body: Builder(
              builder: (ctx) => FilledButton(
                onPressed: () => showDialog<bool>(
                  context: ctx,
                  builder: (_) =>
                      LogDetailDialog(apiClient: apiClient, log: log),
                ),
                child: const Text('Abrir Log'),
              ),
            ),
          ),
        ),
      );

      await tester.tap(find.text('Abrir Log'));
      await tester.pumpAndSettle();

      expect(find.text('Anexos (1)'), findsOneWidget);
      expect(find.textContaining('fatura.pdf'), findsOneWidget);
      expect(find.text('Histórico de Tentativas (1)'), findsOneWidget);
      expect(find.text('Eventos de Webhook (1)'), findsOneWidget);

      await tester.tap(find.text('Reprocessar (Replay)'));
      await tester.pumpAndSettle();
      expect(replayed, isTrue);
    },
  );

  testWidgets(
    'navigates mobile drawer and interacts with LogsPage filters & pagination',
    (tester) async {
      tester.view.physicalSize = const Size(480, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      final mockHttp = MockClient((req) async {
        if (req.url.path == '/v1/notifications/stats') {
          return http.Response(
            jsonEncode({
              'total': 20,
              'byStatus': {'SENT': 20},
              'byChannel': {'EMAIL': 20},
              'byProvider': {'resend-1': 20},
              'sentLast24Hours': 20,
              'failedLast24Hours': 0,
            }),
            200,
          );
        }
        if (req.url.path == '/v1/providers') {
          return http.Response('[]', 200);
        }
        if (req.url.path == '/v1/notifications') {
          final page =
              int.tryParse(req.url.queryParameters['page'] ?? '0') ?? 0;
          return http.Response.bytes(
            utf8.encode(
              jsonEncode({
                'content': [
                  {
                    'id': 'id-$page',
                    'sendId': 'send-1',
                    'destination': 'cliente@exemplo.com',
                    'channel': 'EMAIL',
                    'usedProvider': 'resend-1',
                    'subject': 'Aviso',
                    'body': 'Mensagem página $page',
                    'html': false,
                    'attachmentsCount': 2,
                    'attachments': [
                      {
                        'filename': 'a.pdf',
                        'contentType': 'application/pdf',
                        'sizeBytes': 1024,
                      },
                    ],
                    'metadata': {},
                    'status': 'DLQ',
                    'attemptCount': 3,
                    'maxAttempts': 3,
                    'attempts': [],
                    'createdAt': '2026-12-25T10:00:00Z',
                  },
                ],
                'page': {
                  'size': 15,
                  'number': page,
                  'totalElements': 20,
                  'totalPages': 2,
                },
              }),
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

      // Open mobile drawer and go to Histórico
      await tester.tap(find.byTooltip('Menu'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Histórico'));
      await tester.pumpAndSettle();

      expect(find.text('2 anexo(s)'), findsOneWidget);
      expect(find.text('Página 1 de 2', findRichText: true), findsNothing);
      expect(find.textContaining('Página 1 de 2'), findsOneWidget);

      await tester.ensureVisible(find.text('Próxima'));
      await tester.tap(find.text('Próxima'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Página 2 de 2'), findsOneWidget);

      await tester.ensureVisible(find.text('Limpar'));
      await tester.tap(find.text('Limpar'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Página 1 de 2'), findsOneWidget);
    },
  );
}
