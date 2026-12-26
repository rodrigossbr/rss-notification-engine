import 'package:material_ui/material_ui.dart';

import 'app.dart';
import 'core/api/notification_api_client.dart';
import 'core/state/app_settings_controller.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final settings = AppSettingsController();
  await settings.load();

  final apiClient = NotificationApiClient(
    baseUrlProvider: () => settings.apiBaseUrl,
    apiKeyProvider: () => settings.apiKey,
  );

  runApp(
    RssNotificationEngineApp(
      settings: settings,
      apiClient: apiClient,
    ),
  );
}
