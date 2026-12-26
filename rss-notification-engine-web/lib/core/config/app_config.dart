enum AppEnvironment {
  local('local', 'LOCAL'),
  dev('dev', 'DEV'),
  hml('hml', 'HML'),
  prod('prod', 'PROD'),
  test('test', 'TEST');

  const AppEnvironment(this.key, this.badgeLabel);

  final String key;
  final String badgeLabel;

  bool get isProduction => this == prod;

  static AppEnvironment fromName(String value) {
    final normalized = value.trim().toLowerCase();
    return AppEnvironment.values.firstWhere(
      (env) => env.key == normalized,
      orElse: () => AppEnvironment.local,
    );
  }
}

class AppConfig {
  const AppConfig._();

  static const String environmentName = String.fromEnvironment(
    'APP_ENV',
    defaultValue: 'local',
  );

  static AppEnvironment get environment =>
      AppEnvironment.fromName(environmentName);

  static const String defaultApiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://localhost:8080',
  );

  static const String apiKeyHeader = String.fromEnvironment(
    'API_KEY_HEADER',
    defaultValue: 'X-API-Key',
  );

  static const String defaultApiKey = String.fromEnvironment(
    'API_KEY',
    defaultValue: '',
  );

  static const String appVersion = String.fromEnvironment(
    'APP_VERSION',
    defaultValue: '0.1.1',
  );

  static const bool _showEnvBadgeFlag = bool.fromEnvironment(
    'SHOW_ENV_BADGE',
    defaultValue: true,
  );

  static bool get showEnvBadge =>
      _showEnvBadgeFlag && !environment.isProduction;

  static const bool allowConnectionOverride = bool.fromEnvironment(
    'ALLOW_CONNECTION_OVERRIDE',
    defaultValue: true,
  );

  static const String githubUrl =
      'https://github.com/rodrigossbr/rss-notification-engine';
}
