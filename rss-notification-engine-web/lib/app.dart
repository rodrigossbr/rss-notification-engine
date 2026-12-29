import 'package:material_ui/material_ui.dart';

import 'core/api/notification_api_client.dart';
import 'core/config/app_config.dart';
import 'core/i18n/app_i18n.dart';
import 'core/models/notification_models.dart';
import 'core/state/app_settings_controller.dart';
import 'core/theme/app_theme.dart';
import 'features/home/home_page.dart';
import 'features/logs/logs_page.dart';
import 'features/providers/providers_page.dart';
import 'features/send/send_notification_page.dart';
import 'features/settings/settings_dialog.dart';
import 'shared/widgets/app_shell.dart';

class RssNotificationEngineApp extends StatefulWidget {
  const RssNotificationEngineApp({
    super.key,
    required this.settings,
    required this.apiClient,
    this.checkHealthOnStart = true,
    this.filePickerOverride,
  });

  final AppSettingsController settings;
  final NotificationApiClient apiClient;
  final bool checkHealthOnStart;
  final Future<List<NotificationAttachmentPayload>> Function()?
  filePickerOverride;

  @override
  State<RssNotificationEngineApp> createState() =>
      _RssNotificationEngineAppState();
}

class _RssNotificationEngineAppState extends State<RssNotificationEngineApp> {
  int _selectedIndex = 0;
  int _refreshToken = 0;

  List<NavDestinationItem> _buildDestinations(AppStrings s) => [
    NavDestinationItem(
      label: s.navHomeLabel,
      icon: Icons.dashboard_outlined,
      selectedIcon: Icons.dashboard_rounded,
      title: s.navHomeTitle,
    ),
    NavDestinationItem(
      label: s.navSendLabel,
      icon: Icons.send_outlined,
      selectedIcon: Icons.send_rounded,
      title: s.navSendTitle,
    ),
    NavDestinationItem(
      label: s.navProvidersLabel,
      icon: Icons.dns_outlined,
      selectedIcon: Icons.dns_rounded,
      title: s.navProvidersTitle,
    ),
    NavDestinationItem(
      label: s.navLogsLabel,
      icon: Icons.history_outlined,
      selectedIcon: Icons.history_rounded,
      title: s.navLogsTitle,
    ),
  ];

  @override
  void initState() {
    super.initState();
    if (widget.checkHealthOnStart && AppConfig.showApiStatusBadge) {
      _refreshHealth();
    }
  }

  Future<void> _refreshHealth() async {
    final online = await widget.apiClient.checkHealth();
    if (!mounted) return;
    widget.settings.setApiOnline(online);
  }

  Future<void> _openSettings(BuildContext navContext) async {
    final saved = await showDialog<bool>(
      context: navContext,
      barrierDismissible: false,
      builder: (_) => SettingsDialog(
        settings: widget.settings,
        apiClient: widget.apiClient,
      ),
    );
    if (saved == true && mounted) {
      setState(() => _refreshToken++);
    }
  }

  Widget _buildPage() {
    return switch (_selectedIndex) {
      0 => HomePage(
        key: ValueKey('home-$_refreshToken'),
        apiClient: widget.apiClient,
        onNavigate: (idx) => setState(() => _selectedIndex = idx),
      ),
      1 => SendNotificationPage(
        key: ValueKey('send-$_refreshToken'),
        apiClient: widget.apiClient,
        onOpenLogs: () => setState(() => _selectedIndex = 3),
        filePickerOverride: widget.filePickerOverride,
      ),
      2 => ProvidersPage(
        key: ValueKey('providers-$_refreshToken'),
        apiClient: widget.apiClient,
      ),
      _ => LogsPage(
        key: ValueKey('logs-$_refreshToken'),
        apiClient: widget.apiClient,
      ),
    };
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: widget.settings,
      builder: (context, _) {
        final strings = widget.settings.lang == AppLang.en
            ? AppStrings.en
            : AppStrings.pt;
        return AppI18nScope(
          lang: widget.settings.lang,
          child: MaterialApp(
            title: 'RSS Notification Engine',
            debugShowCheckedModeBanner: false,
            themeMode: widget.settings.themeMode,
            theme: AppTheme.light(),
            darkTheme: AppTheme.dark(),
            home: Builder(
              builder: (navContext) => AppShell(
                selectedIndex: _selectedIndex,
                destinations: _buildDestinations(strings),
                onSelect: (index) => setState(() => _selectedIndex = index),
                settings: widget.settings,
                onOpenSettings: () => _openSettings(navContext),
                child: _buildPage(),
              ),
            ),
          ),
        );
      },
    );
  }
}
