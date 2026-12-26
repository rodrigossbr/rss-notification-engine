import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../config/app_config.dart';

class AppSettingsController extends ChangeNotifier {
  AppSettingsController({
    ThemeMode initialThemeMode = ThemeMode.dark,
    String? initialApiBaseUrl,
    String? initialApiKey,
  }) : _themeMode = initialThemeMode,
       _apiBaseUrl = initialApiBaseUrl ?? AppConfig.defaultApiBaseUrl,
       _apiKey = initialApiKey ?? AppConfig.defaultApiKey;

  static const _keyTheme = 'rss_notif_theme';
  static const _keyApiBaseUrl = 'rss_notif_api_base_url';
  static const _keyApiKey = 'rss_notif_api_key';

  ThemeMode _themeMode;
  String _apiBaseUrl;
  String _apiKey;
  bool? _apiOnline;

  ThemeMode get themeMode => _themeMode;
  bool get isDarkMode => _themeMode == ThemeMode.dark;
  String get apiBaseUrl => _apiBaseUrl;
  String get apiKey => _apiKey;
  bool? get apiOnline => _apiOnline;

  Future<void> load() async {
    try {
      final prefs = await SharedPreferences.getInstance();
      final savedTheme = prefs.getString(_keyTheme);
      if (savedTheme == 'light') {
        _themeMode = ThemeMode.light;
      } else if (savedTheme == 'dark') {
        _themeMode = ThemeMode.dark;
      }
      final savedUrl = prefs.getString(_keyApiBaseUrl);
      if (AppConfig.allowConnectionOverride &&
          savedUrl != null &&
          savedUrl.trim().isNotEmpty) {
        _apiBaseUrl = savedUrl.trim();
      }
      final savedKey = prefs.getString(_keyApiKey);
      if (AppConfig.allowConnectionOverride && savedKey != null) {
        _apiKey = savedKey;
      }
      notifyListeners();
    } catch (_) {
      // Ignore storage failures in test/restricted environments.
    }
  }

  Future<void> toggleTheme() async {
    _themeMode = _themeMode == ThemeMode.dark ? ThemeMode.light : ThemeMode.dark;
    notifyListeners();
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(
        _keyTheme,
        _themeMode == ThemeMode.dark ? 'dark' : 'light',
      );
    } catch (_) {}
  }

  Future<void> updateConnection({
    required String apiBaseUrl,
    required String apiKey,
  }) async {
    final normalized = apiBaseUrl.trim().isEmpty
        ? AppConfig.defaultApiBaseUrl
        : apiBaseUrl.trim();
    _apiBaseUrl = normalized;
    _apiKey = apiKey.trim();
    notifyListeners();
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_keyApiBaseUrl, _apiBaseUrl);
      await prefs.setString(_keyApiKey, _apiKey);
    } catch (_) {}
  }

  void setApiOnline(bool? online) {
    if (_apiOnline == online) return;
    _apiOnline = online;
    notifyListeners();
  }
}
