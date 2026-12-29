import 'dart:ui' as ui;

import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../config/app_config.dart';
import '../i18n/app_i18n.dart';
import '../i18n/url_lang_sync.dart';

class AppSettingsController extends ChangeNotifier {
  AppSettingsController({
    ThemeMode initialThemeMode = ThemeMode.dark,
    AppLang initialLang = AppLang.pt,
    String? initialApiBaseUrl,
    String? initialApiKey,
  }) : _themeMode = initialThemeMode,
       _lang = initialLang,
       _apiBaseUrl = initialApiBaseUrl ?? AppConfig.defaultApiBaseUrl,
       _apiKey = initialApiKey ?? AppConfig.defaultApiKey;

  static const _keyTheme = 'rss_notif_theme';
  static const _keyLang = 'rss_notif_lang';
  static const _keyApiBaseUrl = 'rss_notif_api_base_url';
  static const _keyApiKey = 'rss_notif_api_key';

  ThemeMode _themeMode;
  AppLang _lang;
  String _apiBaseUrl;
  String _apiKey;
  bool? _apiOnline;

  ThemeMode get themeMode => _themeMode;
  bool get isDarkMode => _themeMode == ThemeMode.dark;
  AppLang get lang => _lang;
  String get apiBaseUrl => _apiBaseUrl;
  String get apiKey => _apiKey;
  bool? get apiOnline => _apiOnline;

  Future<void> load({
    String? urlLangOverride,
    String? localeLanguageCode,
  }) async {
    String? savedLang;
    try {
      final prefs = await SharedPreferences.getInstance();
      final savedTheme = prefs.getString(_keyTheme);
      if (savedTheme == 'light') {
        _themeMode = ThemeMode.light;
      } else if (savedTheme == 'dark') {
        _themeMode = ThemeMode.dark;
      }
      savedLang = prefs.getString(_keyLang);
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
    } catch (_) {
      // Ignore storage failures in test/restricted environments.
    }

    final urlLang = urlLangOverride ?? Uri.base.queryParameters['lang'];
    final deviceLang =
        localeLanguageCode ??
        ui.PlatformDispatcher.instance.locale.languageCode;
    _lang = resolveInitialAppLang(
      urlLang: urlLang,
      savedLang: savedLang,
      localeLanguageCode: deviceLang,
    );
    notifyListeners();
  }

  Future<void> toggleTheme() async {
    _themeMode = _themeMode == ThemeMode.dark
        ? ThemeMode.light
        : ThemeMode.dark;
    notifyListeners();
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(
        _keyTheme,
        _themeMode == ThemeMode.dark ? 'dark' : 'light',
      );
    } catch (_) {}
  }

  Future<void> setLang(AppLang next) async {
    if (_lang == next) return;
    _lang = next;
    syncUrlLangQuery(next.code);
    notifyListeners();
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setString(_keyLang, next.code);
    } catch (_) {}
  }

  Future<void> toggleLang() => setLang(_lang.opposite);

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
