import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:rss_notification_engine_web/core/api/api_exception.dart';
import 'package:rss_notification_engine_web/core/i18n/app_i18n.dart';
import 'package:rss_notification_engine_web/core/i18n/url_lang_sync.dart';
import 'package:rss_notification_engine_web/core/models/enums.dart';
import 'package:rss_notification_engine_web/core/models/notification_models.dart';
import 'package:rss_notification_engine_web/core/models/provider_models.dart';
import 'package:rss_notification_engine_web/core/state/app_settings_controller.dart';
import 'package:rss_notification_engine_web/core/utils/file_picker_helper.dart';
import 'package:rss_notification_engine_web/core/utils/url_launcher_helper.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  group('file_picker_helper & url_launcher_helper', () {
    test('formats file sizes across B, KB, and MB', () {
      expect(formatFileSize(512), '512 B');
      expect(formatFileSize(2048), '2.0 KB');
      expect(formatFileSize(2 * 1024 * 1024), '2.00 MB');
    });

    test('infers MIME types from browser type or filename extension', () {
      expect(inferMimeType('file.bin', 'Text/CSV '), 'text/csv');
      expect(inferMimeType('doc.pdf', ''), 'application/pdf');
      expect(inferMimeType('img.png', null), 'image/png');
      expect(inferMimeType('img.jpg', null), 'image/jpeg');
      expect(inferMimeType('img.jpeg', null), 'image/jpeg');
      expect(inferMimeType('img.webp', null), 'image/webp');
      expect(inferMimeType('anim.gif', null), 'image/gif');
      expect(inferMimeType('vid.mp4', null), 'video/mp4');
      expect(inferMimeType('aud.mp3', null), 'audio/mpeg');
      expect(inferMimeType('aud.ogg', null), 'audio/ogg');
      expect(inferMimeType('aud.opus', null), 'audio/ogg');
      expect(inferMimeType('note.txt', null), 'text/plain');
      expect(inferMimeType('data.csv', null), 'text/csv');
      expect(inferMimeType('data.json', null), 'application/json');
      expect(inferMimeType('data.xml', null), 'application/xml');
      expect(inferMimeType('pack.zip', null), 'application/zip');
      expect(inferMimeType('old.doc', null), 'application/msword');
      expect(
        inferMimeType('new.docx', null),
        'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
      );
      expect(inferMimeType('old.xls', null), 'application/vnd.ms-excel');
      expect(
        inferMimeType('new.xlsx', null),
        'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      );
      expect(inferMimeType('noext', null), 'application/octet-stream');
      expect(inferMimeType('file.unknown', null), 'application/octet-stream');
    });

    test('executes VM stubs cleanly', () async {
      expect(await pickAttachmentFiles(accept: '.pdf'), isEmpty);
      expect(() => openExternalUrl('https://example.com'), returnsNormally);
    });
  });

  group('ApiException', () {
    test(
      'parses RFC 7807 ProblemDetail, title-only, plain text, and empty bodies',
      () {
        final full = ApiException.fromResponse(
          400,
          '{"title":"Erro","detail":"Inválido","errors":{"email":"inválido"}}',
        );
        expect(full.statusCode, 400);
        expect(full.title, 'Erro');
        expect(full.fieldErrors['email'], 'inválido');
        expect(full.toString(), contains('Inválido'));

        final titleOnly = ApiException.fromResponse(
          403,
          '{"title":"Proibido"}',
        );
        expect(titleOnly.message, 'Proibido');

        final statusOnly = ApiException.fromResponse(500, '{}');
        expect(statusOnly.message, 'Erro HTTP 500');

        final plainText = ApiException.fromResponse(502, 'Bad Gateway');
        expect(plainText.message, 'Bad Gateway');

        final empty = ApiException.fromResponse(503, '   ');
        expect(empty.message, 'Erro HTTP 503');
      },
    );
  });

  group('Enums & Models', () {
    test('parses all enum values and fallbacks', () {
      for (final ch in NotificationChannel.values) {
        expect(NotificationChannel.fromApi(ch.apiValue), ch);
      }
      expect(NotificationChannel.fromApi('invalid'), NotificationChannel.email);

      for (final st in NotificationStatus.values) {
        expect(NotificationStatus.fromApi(st.apiValue), st);
      }
      expect(NotificationStatus.fromApi('invalid'), NotificationStatus.pending);
      expect(NotificationStatus.failed.canReplay, isTrue);
      expect(NotificationStatus.dlq.canReplay, isTrue);
      expect(NotificationStatus.bounced.canReplay, isTrue);
      expect(NotificationStatus.sent.canReplay, isFalse);

      for (final pt in ProviderType.values) {
        expect(ProviderType.fromApi(pt.apiValue), pt);
      }
      expect(ProviderType.fromApi('invalid'), ProviderType.mock);
    });

    test('serializes payloads and parses models with optional fields', () {
      const sendPayload = NotificationSendPayload(
        sendId: 'send-1',
        idempotencyKey: 'idem-1',
        destination: ' user@test.com ',
        channel: NotificationChannel.email,
        providerCode: 'resend-1',
        subject: 'Assunto',
        body: 'Corpo',
        html: true,
        attachments: [
          NotificationAttachmentPayload(
            filename: 'a.pdf',
            contentType: 'application/pdf',
            contentBase64: 'YWJj',
            sizeBytes: 3,
          ),
        ],
        metadata: {'k': 'v'},
        maxAttempts: 4,
      );
      final json = sendPayload.toJson();
      expect(json['sendId'], 'send-1');
      expect(json['idempotencyKey'], 'idem-1');
      expect(json['providerCode'], 'resend-1');
      expect(json['maxAttempts'], 4);

      const upsert = ProviderUpsertPayload(
        code: ' resend-1 ',
        name: ' Resend ',
        channel: NotificationChannel.email,
        type: ProviderType.resend,
        enabled: true,
        priority: 5,
        description: ' Principal ',
        settings: {'from': 'a@b.com'},
      );
      final upsertJson = upsert.toJson();
      expect(upsertJson['code'], 'resend-1');
      expect(upsertJson['description'], 'Principal');

      final cfg = ProviderConfigModel.fromJson({
        'id': '1',
        'code': 'resend-1',
        'name': 'Resend',
        'channel': 'EMAIL',
        'type': 'RESEND',
        'enabled': true,
        'priority': 10,
        'settings': {'from': 'a@b.com'},
        'createdAt': '2026-12-25T10:00:00Z',
        'updatedAt': '2026-12-25T10:05:00Z',
      });
      expect(cfg.createdAt, isNotNull);
      expect(cfg.updatedAt, isNotNull);

      final testRes = ProviderTestResult.fromJson({
        'providerCode': 'resend-1',
        'providerType': 'RESEND',
        'providerMessageId': 'msg-1',
        'rawResponse': 'OK',
      });
      expect(testRes.providerMessageId, 'msg-1');

      final attempt = DeliveryAttemptModel.fromJson({
        'attemptNumber': 1,
        'providerCode': 'resend-1',
        'providerType': 'RESEND',
        'success': true,
        'providerMessageId': 'm1',
        'durationMs': 42,
        'attemptedAt': '2026-12-25T10:00:00Z',
      });
      expect(attempt.durationMs, 42);
      expect(attempt.attemptedAt, isNotNull);

      final flatPage = PagedResponse<String>.fromJson({
        'content': [
          {'v': 'x'},
        ],
        'number': 1,
        'size': 10,
        'totalElements': 11,
        'totalPages': 2,
      }, (m) => m['v'].toString());
      expect(flatPage.page, 1);
      expect(flatPage.totalPages, 2);
    });
  });

  group('AppSettingsController', () {
    test(
      'loads, toggles theme, updates connection, and tracks API online state',
      () async {
        SharedPreferences.setMockInitialValues({
          'rss_notif_theme': 'light',
          'rss_notif_api_base_url': 'https://custom.api',
          'rss_notif_api_key': 'my-key',
        });

        final controller = AppSettingsController();
        await controller.load();
        expect(controller.themeMode, ThemeMode.light);
        expect(controller.isDarkMode, isFalse);
        expect(controller.apiBaseUrl, 'https://custom.api');
        expect(controller.apiKey, 'my-key');

        await controller.toggleTheme();
        expect(controller.isDarkMode, isTrue);
        await controller.toggleTheme();
        expect(controller.isDarkMode, isFalse);

        await controller.updateConnection(
          apiBaseUrl: 'https://updated.api',
          apiKey: 'new-key',
        );
        expect(controller.apiBaseUrl, 'https://updated.api');
        expect(controller.apiKey, 'new-key');

        await controller.updateConnection(apiBaseUrl: '   ', apiKey: '');
        expect(controller.apiBaseUrl, isNotEmpty);

        controller.setApiOnline(true);
        expect(controller.apiOnline, isTrue);
        controller.setApiOnline(true); // no-op branch
        controller.setApiOnline(false);
        expect(controller.apiOnline, isFalse);

        SharedPreferences.setMockInitialValues({'rss_notif_theme': 'dark'});
        final darkController = AppSettingsController(
          initialThemeMode: ThemeMode.light,
        );
        await darkController.load();
        expect(darkController.isDarkMode, isTrue);
      },
    );

    test(
      'resolves language priority (?lang= > saved > locale) and toggles PT/EN',
      () async {
        expect(parseLangParam(null), isNull);
        expect(parseLangParam('pt-BR'), AppLang.pt);
        expect(parseLangParam('en_US'), AppLang.en);
        expect(parseLangParam('fr'), isNull);

        expect(
          resolveInitialAppLang(
            urlLang: 'en',
            savedLang: 'pt',
            localeLanguageCode: 'pt',
          ),
          AppLang.en,
        );
        expect(
          resolveInitialAppLang(savedLang: 'pt', localeLanguageCode: 'en'),
          AppLang.pt,
        );
        expect(resolveInitialAppLang(localeLanguageCode: 'en'), AppLang.en);
        expect(resolveInitialAppLang(localeLanguageCode: 'pt'), AppLang.pt);
        expect(resolveInitialAppLang(localeLanguageCode: ''), AppLang.pt);

        expect(() => syncUrlLangQuery('en'), returnsNormally);

        SharedPreferences.setMockInitialValues({'rss_notif_lang': 'pt'});
        final controller = AppSettingsController();
        await controller.load(urlLangOverride: 'en', localeLanguageCode: 'pt');
        expect(controller.lang, AppLang.en);

        await controller.setLang(AppLang.en); // no-op branch
        await controller.toggleLang();
        expect(controller.lang, AppLang.pt);
        await controller.toggleLang();
        expect(controller.lang, AppLang.en);

        final prefs = await SharedPreferences.getInstance();
        expect(prefs.getString('rss_notif_lang'), 'en');

        // Verify English strings & setting metadata branches
        expect(AppStrings.en.heroTitle, contains('Asynchronous'));
        expect(AppStrings.en.attemptsOption(1), '1 attempt');
        expect(AppStrings.en.attemptsOption(3), '3 attempts');
        expect(AppStrings.en.attachmentsCountChip(1), '1 attachment');
        expect(AppStrings.en.attachmentsCountChip(2), '2 attachments');
        expect(
          AppStrings.en.settingMeta(ProviderType.mock, 'simulateFailure'),
          isNotNull,
        );
        expect(AppStrings.en.settingMeta(ProviderType.mock, 'unknown'), isNull);
        for (final key in [
          'baseUrl',
          'apiKey',
          'from',
          'webhookSecret',
          'accessToken',
        ]) {
          expect(AppStrings.en.settingMeta(ProviderType.mock, key), isNotNull);
        }
      },
    );
  });
}
