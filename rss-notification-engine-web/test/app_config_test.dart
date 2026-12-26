import 'package:flutter_test/flutter_test.dart';
import 'package:rss_notification_engine_web/core/config/app_config.dart';

void main() {
  group('AppEnvironment & AppConfig', () {
    test('parses all supported environment names with local fallback', () {
      expect(AppEnvironment.fromName('local'), AppEnvironment.local);
      expect(AppEnvironment.fromName('DEV'), AppEnvironment.dev);
      expect(AppEnvironment.fromName('hml'), AppEnvironment.hml);
      expect(AppEnvironment.fromName('prod'), AppEnvironment.prod);
      expect(AppEnvironment.fromName('test'), AppEnvironment.test);
      expect(AppEnvironment.fromName('unknown'), AppEnvironment.local);
      expect(AppEnvironment.prod.isProduction, isTrue);
      expect(AppEnvironment.hml.isProduction, isFalse);
    });

    test('exposes valid default configuration values', () {
      expect(AppConfig.defaultApiBaseUrl, isNotEmpty);
      expect(AppConfig.apiKeyHeader, 'X-API-Key');
      expect(AppConfig.appVersion, isNotEmpty);
    });
  });
}
