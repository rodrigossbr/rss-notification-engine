import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/config/app_config.dart';
import '../../core/i18n/app_i18n.dart';
import '../../core/state/app_settings_controller.dart';

class SettingsDialog extends StatefulWidget {
  const SettingsDialog({
    super.key,
    required this.settings,
    required this.apiClient,
  });

  final AppSettingsController settings;
  final NotificationApiClient apiClient;

  @override
  State<SettingsDialog> createState() => _SettingsDialogState();
}

class _SettingsDialogState extends State<SettingsDialog> {
  late final TextEditingController _urlController;
  late final TextEditingController _apiKeyController;
  bool _obscureKey = true;
  bool _testing = false;
  bool? _testResult;

  @override
  void initState() {
    super.initState();
    _urlController = TextEditingController(text: widget.settings.apiBaseUrl);
    _apiKeyController = TextEditingController(text: widget.settings.apiKey);
  }

  @override
  void dispose() {
    _urlController.dispose();
    _apiKeyController.dispose();
    super.dispose();
  }

  Future<void> _testConnection() async {
    setState(() {
      _testing = true;
      _testResult = null;
    });

    final tempClient = NotificationApiClient(
      baseUrlProvider: () => _urlController.text.trim().isEmpty
          ? AppConfig.defaultApiBaseUrl
          : _urlController.text.trim(),
      apiKeyProvider: () => _apiKeyController.text.trim(),
    );

    final ok = await tempClient.checkHealth();
    if (!mounted) return;
    setState(() {
      _testing = false;
      _testResult = ok;
    });
  }

  Future<void> _save() async {
    await widget.settings.updateConnection(
      apiBaseUrl: _urlController.text,
      apiKey: _apiKeyController.text,
    );
    final online = await widget.apiClient.checkHealth();
    widget.settings.setApiOnline(online);
    if (!mounted) return;
    Navigator.of(context).pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppStrings.of(context);
    final scheme = Theme.of(context).colorScheme;
    return AlertDialog(
      title: Row(
        children: [
          const Icon(Icons.tune_rounded),
          const SizedBox(width: 10),
          Text(s.settingsTitle),
        ],
      ),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(2, 6, 4, 4),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                s.settingsDesc,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: scheme.onSurface.withValues(alpha: 0.75)),
              ),
              const SizedBox(height: 18),
              TextField(
                controller: _urlController,
                decoration: InputDecoration(
                  labelText: s.apiBaseUrlLabel,
                  hintText: 'http://localhost:8080',
                  prefixIcon: const Icon(Icons.link),
                ),
              ),
              const SizedBox(height: 14),
              TextField(
                controller: _apiKeyController,
                obscureText: _obscureKey,
                decoration: InputDecoration(
                  labelText: s.apiKeyLabel,
                  hintText: s.apiKeyHint,
                  prefixIcon: const Icon(Icons.vpn_key_outlined),
                  suffixIcon: IconButton(
                    tooltip: _obscureKey ? s.showTooltip : s.hideTooltip,
                    icon: Icon(
                      _obscureKey
                          ? Icons.visibility_outlined
                          : Icons.visibility_off_outlined,
                    ),
                    onPressed: () => setState(() => _obscureKey = !_obscureKey),
                  ),
                ),
              ),
              const SizedBox(height: 14),
              Row(
                children: [
                  OutlinedButton.icon(
                    onPressed: _testing ? null : _testConnection,
                    icon: _testing
                        ? const SizedBox(
                            width: 14,
                            height: 14,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : const Icon(
                            Icons.health_and_safety_outlined,
                            size: 18,
                          ),
                    label: Text(s.testHealthBtn),
                  ),
                  const SizedBox(width: 12),
                  if (_testResult != null)
                    Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(
                          _testResult! ? Icons.check_circle : Icons.cancel,
                          size: 18,
                          color: _testResult!
                              ? const Color(0xFF34D399)
                              : scheme.error,
                        ),
                        const SizedBox(width: 6),
                        Text(
                          _testResult! ? s.connectedLabel : s.noResponseLabel,
                          style: TextStyle(
                            fontWeight: FontWeight.w600,
                            color: _testResult!
                                ? const Color(0xFF34D399)
                                : scheme.error,
                          ),
                        ),
                      ],
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () {
            _urlController.text = AppConfig.defaultApiBaseUrl;
            _apiKeyController.clear();
          },
          child: Text(s.restoreDefaultsBtn),
        ),
        TextButton(
          onPressed: () => Navigator.of(context).pop(false),
          child: Text(s.cancel),
        ),
        FilledButton(onPressed: _save, child: Text(s.save)),
      ],
    );
  }
}
