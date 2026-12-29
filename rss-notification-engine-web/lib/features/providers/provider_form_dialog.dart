import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/i18n/app_i18n.dart';
import '../../core/models/enums.dart';
import '../../core/models/provider_models.dart';
import '../../shared/widgets/feedback_banner.dart';

class ProviderFormDialog extends StatefulWidget {
  const ProviderFormDialog({
    super.key,
    required this.apiClient,
    required this.catalog,
    this.existing,
  });

  final NotificationApiClient apiClient;
  final ProviderCatalogModel catalog;
  final ProviderConfigModel? existing;

  bool get isEdit => existing != null;

  @override
  State<ProviderFormDialog> createState() => _ProviderFormDialogState();
}

class _ProviderFormDialogState extends State<ProviderFormDialog> {
  final _formKey = GlobalKey<FormState>();
  final _scrollController = ScrollController();

  late final TextEditingController _codeController;
  late final TextEditingController _nameController;
  late final TextEditingController _priorityController;
  late final TextEditingController _descriptionController;

  late NotificationChannel _channel;
  late ProviderType _type;
  late bool _enabled;

  final Map<String, TextEditingController> _settingControllers = {};
  final Map<String, bool> _obscureSecret = {};
  final List<_CustomSettingRow> _extraSettings = [];

  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    final ex = widget.existing;
    _codeController = TextEditingController(text: ex?.code ?? '');
    _nameController = TextEditingController(text: ex?.name ?? '');
    _priorityController = TextEditingController(
      text: (ex?.priority ?? 10).toString(),
    );
    _descriptionController = TextEditingController(text: ex?.description ?? '');
    _channel = ex?.channel ?? NotificationChannel.email;
    _enabled = ex?.enabled ?? true;

    final supported = widget.catalog.typesForChannel(_channel);
    _type =
        ex?.type ??
        (supported.isNotEmpty ? supported.first.type : ProviderType.mock);

    _rebuildSettingControllers(initialValues: ex?.settings ?? const {});
  }

  @override
  void dispose() {
    _scrollController.dispose();
    _codeController.dispose();
    _nameController.dispose();
    _priorityController.dispose();
    _descriptionController.dispose();
    for (final c in _settingControllers.values) {
      c.dispose();
    }
    for (final row in _extraSettings) {
      row.dispose();
    }
    super.dispose();
  }

  ProviderTypeCatalogInfo? get _typeInfo => widget.catalog.findType(_type);

  void _rebuildSettingControllers({
    Map<String, String> initialValues = const {},
  }) {
    final currentValues = <String, String>{
      for (final e in _settingControllers.entries) e.key: e.value.text,
      ...initialValues,
    };

    for (final c in _settingControllers.values) {
      c.dispose();
    }
    _settingControllers.clear();
    _obscureSecret.clear();

    for (final row in _extraSettings) {
      row.dispose();
    }
    _extraSettings.clear();

    final info = _typeInfo;
    final knownKeys = <String>{
      ...?info?.requiredSettings,
      ...?info?.optionalSettings,
      ...?info?.secretSettings,
    };

    for (final key in knownKeys) {
      final isSecret = info?.secretSettings.contains(key) ?? false;
      _settingControllers[key] = TextEditingController(
        text: currentValues[key] ?? '',
      );
      if (isSecret) _obscureSecret[key] = true;
    }

    for (final entry in initialValues.entries) {
      if (!knownKeys.contains(entry.key)) {
        _extraSettings.add(
          _CustomSettingRow(keyText: entry.key, valueText: entry.value),
        );
      }
    }
  }

  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;

    final settings = <String, String>{};
    _settingControllers.forEach((k, ctrl) {
      final value = ctrl.text.trim();
      if (value.isNotEmpty) {
        settings[k] = value;
      }
    });
    for (final row in _extraSettings) {
      final k = row.keyController.text.trim();
      final v = row.valueController.text.trim();
      if (k.isNotEmpty && v.isNotEmpty) {
        settings[k] = v;
      }
    }

    final payload = ProviderUpsertPayload(
      code: _codeController.text,
      name: _nameController.text,
      channel: _channel,
      type: _type,
      enabled: _enabled,
      priority: int.tryParse(_priorityController.text.trim()) ?? 10,
      description: _descriptionController.text,
      settings: settings,
    );

    setState(() {
      _saving = true;
      _error = null;
    });

    try {
      final saved = widget.isEdit
          ? await widget.apiClient.updateProvider(
              widget.existing!.code,
              payload,
            )
          : await widget.apiClient.createProvider(payload);
      if (!mounted) return;
      Navigator.of(context).pop(saved);
    } catch (ex) {
      if (!mounted) return;
      setState(() {
        _error = ex.toString();
        _saving = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppStrings.of(context);
    final scheme = Theme.of(context).colorScheme;
    final supportedTypes = widget.catalog.typesForChannel(_channel);
    final info = _typeInfo;

    return AlertDialog(
      title: Row(
        children: [
          Icon(widget.isEdit ? Icons.edit_outlined : Icons.add_circle_outline),
          const SizedBox(width: 10),
          Text(widget.isEdit ? s.editProviderTitle : s.newProvider),
        ],
      ),
      content: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 640, maxHeight: 560),
        child: SizedBox(
          width: 640,
          child: Scrollbar(
            controller: _scrollController,
            thumbVisibility: true,
            child: SingleChildScrollView(
              controller: _scrollController,
              padding: const EdgeInsets.fromLTRB(2, 10, 14, 12),
              child: Form(
                key: _formKey,
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (_error != null) ...[
                      FeedbackBanner(message: _error!, isError: true),
                      const SizedBox(height: 16),
                    ],
                    Row(
                      children: [
                        Expanded(
                          child: TextFormField(
                            controller: _codeController,
                            enabled: !widget.isEdit,
                            onChanged: (_) => setState(() {}),
                            decoration: InputDecoration(
                              labelText: s.codeFieldLabel,
                              hintText: s.codeFieldHint,
                            ),
                            validator: (v) => (v == null || v.trim().isEmpty)
                                ? s.codeRequiredError
                                : null,
                          ),
                        ),
                        const SizedBox(width: 14),
                        Expanded(
                          child: TextFormField(
                            controller: _nameController,
                            decoration: InputDecoration(
                              labelText: s.nameFieldLabel,
                              hintText: s.nameFieldHint,
                            ),
                            validator: (v) => (v == null || v.trim().isEmpty)
                                ? s.nameRequiredError
                                : null,
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 16),
                    Row(
                      children: [
                        Expanded(
                          flex: 2,
                          child: DropdownButtonFormField<NotificationChannel>(
                            isExpanded: true,
                            initialValue: _channel,
                            decoration: InputDecoration(
                              labelText: s.channelFieldLabel,
                            ),
                            items: NotificationChannel.values
                                .map(
                                  (c) => DropdownMenuItem(
                                    value: c,
                                    child: Text(
                                      s.channelLabel(c),
                                      overflow: TextOverflow.ellipsis,
                                    ),
                                  ),
                                )
                                .toList(),
                            onChanged: (value) {
                              if (value == null) return;
                              setState(() {
                                _channel = value;
                                final types = widget.catalog.typesForChannel(
                                  value,
                                );
                                if (types.isNotEmpty &&
                                    !types.any((t) => t.type == _type)) {
                                  _type = types.first.type;
                                }
                                _rebuildSettingControllers();
                              });
                            },
                          ),
                        ),
                        const SizedBox(width: 14),
                        Expanded(
                          flex: 4,
                          child: DropdownButtonFormField<ProviderType>(
                            key: ValueKey(
                              '${_channel.apiValue}-${_type.apiValue}',
                            ),
                            isExpanded: true,
                            initialValue:
                                supportedTypes.any((t) => t.type == _type)
                                ? _type
                                : (supportedTypes.isNotEmpty
                                      ? supportedTypes.first.type
                                      : _type),
                            decoration: InputDecoration(
                              labelText: s.typeFieldLabel,
                            ),
                            items: supportedTypes
                                .map(
                                  (t) => DropdownMenuItem(
                                    value: t.type,
                                    child: Text(
                                      t.displayName,
                                      overflow: TextOverflow.ellipsis,
                                    ),
                                  ),
                                )
                                .toList(),
                            onChanged: (value) {
                              if (value == null) return;
                              setState(() {
                                _type = value;
                                _rebuildSettingControllers();
                              });
                            },
                          ),
                        ),
                      ],
                    ),
                    if (info != null && info.freeTierInfo.isNotEmpty) ...[
                      const SizedBox(height: 10),
                      Container(
                        width: double.infinity,
                        padding: const EdgeInsets.all(10),
                        decoration: BoxDecoration(
                          color: scheme.primary.withValues(alpha: 0.1),
                          borderRadius: BorderRadius.circular(8),
                        ),
                        child: Row(
                          children: [
                            Icon(
                              Icons.info_outline,
                              size: 16,
                              color: scheme.primary,
                            ),
                            const SizedBox(width: 8),
                            Expanded(
                              child: Text(
                                info.freeTierInfo,
                                style: Theme.of(context).textTheme.bodySmall,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ],
                    if (info != null && info.webhookSupported) ...[
                      const SizedBox(height: 10),
                      Builder(
                        builder: (context) {
                          final baseUrl = widget.apiClient
                              .baseUrlProvider()
                              .trim()
                              .replaceAll(RegExp(r'/+$'), '');
                          final codePreview =
                              _codeController.text.trim().isEmpty
                              ? s.webhookPlaceholderCode
                              : _codeController.text.trim().toLowerCase();
                          final webhookUrl =
                              '$baseUrl/v1/webhooks/$codePreview';
                          return Container(
                            width: double.infinity,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 10,
                            ),
                            decoration: BoxDecoration(
                              color: scheme.secondary.withValues(alpha: 0.1),
                              borderRadius: BorderRadius.circular(8),
                              border: Border.all(
                                color: scheme.secondary.withValues(alpha: 0.35),
                              ),
                            ),
                            child: Row(
                              children: [
                                Icon(
                                  Icons.webhook_rounded,
                                  size: 18,
                                  color: scheme.secondary,
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Text(
                                        s.webhookBannerHeading,
                                        style: Theme.of(context)
                                            .textTheme
                                            .labelSmall
                                            ?.copyWith(
                                              fontWeight: FontWeight.w700,
                                            ),
                                      ),
                                      const SizedBox(height: 2),
                                      SelectableText(
                                        webhookUrl,
                                        style: Theme.of(context)
                                            .textTheme
                                            .bodySmall,
                                      ),
                                    ],
                                  ),
                                ),
                                IconButton(
                                  tooltip: s.copyWebhookTooltip,
                                  icon: const Icon(
                                    Icons.copy_rounded,
                                    size: 18,
                                  ),
                                  onPressed: () {
                                    Clipboard.setData(
                                      ClipboardData(text: webhookUrl),
                                    );
                                    ScaffoldMessenger.of(context).showSnackBar(
                                      SnackBar(
                                        content: Text(s.webhookCopiedToast),
                                      ),
                                    );
                                  },
                                ),
                              ],
                            ),
                          );
                        },
                      ),
                    ],
                    const SizedBox(height: 18),
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        SizedBox(
                          width: 150,
                          child: TextFormField(
                            controller: _priorityController,
                            keyboardType: TextInputType.number,
                            decoration: InputDecoration(
                              labelText: s.priorityLabel,
                              helperText: s.priorityHelper,
                            ),
                            validator: (v) {
                              final n = int.tryParse((v ?? '').trim());
                              if (n == null || n < 0) return s.priorityError;
                              return null;
                            },
                          ),
                        ),
                        const SizedBox(width: 16),
                        Expanded(
                          child: SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            title: Text(s.enabledTitle),
                            subtitle: Text(s.enabledSubtitle),
                            value: _enabled,
                            onChanged: (v) => setState(() => _enabled = v),
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 18),
                    TextFormField(
                      controller: _descriptionController,
                      decoration: InputDecoration(
                        labelText: s.descFieldLabel,
                        hintText: s.descFieldHint,
                      ),
                    ),
                    const SizedBox(height: 20),
                    const Divider(),
                    const SizedBox(height: 14),
                    Row(
                      children: [
                        Expanded(
                          child: Text(
                            s.providerSettingsHeading(_type.apiValue),
                            overflow: TextOverflow.ellipsis,
                            style: Theme.of(context).textTheme.titleSmall
                                ?.copyWith(fontWeight: FontWeight.w700),
                          ),
                        ),
                        const SizedBox(width: 8),
                        TextButton.icon(
                          onPressed: () {
                            setState(
                              () => _extraSettings.add(_CustomSettingRow()),
                            );
                          },
                          icon: const Icon(Icons.add, size: 18),
                          label: Text(s.extraFieldBtn),
                        ),
                      ],
                    ),
                    if (widget.isEdit)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 12),
                        child: Text(
                          s.maskedSecretsNote,
                          style: Theme.of(context).textTheme.labelSmall
                              ?.copyWith(
                                color: scheme.onSurface.withValues(alpha: 0.7),
                              ),
                        ),
                      ),
                    if (_settingControllers.isEmpty && _extraSettings.isEmpty)
                      Text(
                        s.noRequiredKeysNote,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                          color: scheme.onSurface.withValues(alpha: 0.65),
                        ),
                      )
                    else ...[
                      for (final entry in _settingControllers.entries) ...[
                        const SizedBox(height: 16),
                        Builder(
                          builder: (context) {
                            final key = entry.key;
                            final isRequired =
                                info?.requiredSettings.contains(key) ?? false;
                            final isSecret =
                                info?.secretSettings.contains(key) ?? false;
                            final obscured = _obscureSecret[key] ?? false;
                            final meta = s.settingMeta(_type, key);

                            return TextFormField(
                              controller: entry.value,
                              obscureText: isSecret && obscured,
                              decoration: InputDecoration(
                                labelText: s.settingFieldLabel(
                                  key,
                                  isRequired,
                                  isSecret,
                                ),
                                hintText: meta?.hint,
                                helperText: meta?.helper,
                                helperMaxLines: 2,
                                prefixIcon: Icon(
                                  isSecret ? Icons.lock_outline : Icons.tune,
                                  size: 18,
                                ),
                                suffixIcon: isSecret
                                    ? IconButton(
                                        icon: Icon(
                                          obscured
                                              ? Icons.visibility_outlined
                                              : Icons.visibility_off_outlined,
                                        ),
                                        onPressed: () {
                                          setState(
                                            () =>
                                                _obscureSecret[key] = !obscured,
                                          );
                                        },
                                      )
                                    : null,
                              ),
                              validator: (v) {
                                if (isRequired &&
                                    !widget.isEdit &&
                                    (v == null || v.trim().isEmpty)) {
                                  return s.settingRequiredError(_type.apiValue);
                                }
                                return null;
                              },
                            );
                          },
                        ),
                      ],
                      for (var i = 0; i < _extraSettings.length; i++) ...[
                        const SizedBox(height: 14),
                        Row(
                          children: [
                            Expanded(
                              child: TextField(
                                controller: _extraSettings[i].keyController,
                                decoration: InputDecoration(
                                  labelText: s.extraKeyLabel,
                                  hintText: s.extraKeyHint,
                                ),
                              ),
                            ),
                            const SizedBox(width: 10),
                            Expanded(
                              child: TextField(
                                controller: _extraSettings[i].valueController,
                                decoration: InputDecoration(
                                  labelText: s.valueLabel,
                                ),
                              ),
                            ),
                            IconButton(
                              tooltip: s.removeFieldTooltip,
                              onPressed: () {
                                setState(() {
                                  final removed = _extraSettings.removeAt(i);
                                  removed.dispose();
                                });
                              },
                              icon: const Icon(Icons.delete_outline),
                            ),
                          ],
                        ),
                      ],
                    ],
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _saving ? null : () => Navigator.of(context).pop(),
          child: Text(s.cancel),
        ),
        FilledButton.icon(
          onPressed: _saving ? null : _save,
          icon: _saving
              ? const SizedBox(
                  width: 14,
                  height: 14,
                  child: CircularProgressIndicator(strokeWidth: 2),
                )
              : const Icon(Icons.save_outlined, size: 18),
          label: Text(widget.isEdit ? s.updateBtn : s.registerBtn),
        ),
      ],
    );
  }
}

class _CustomSettingRow {
  _CustomSettingRow({String keyText = '', String valueText = ''})
    : keyController = TextEditingController(text: keyText),
      valueController = TextEditingController(text: valueText);

  final TextEditingController keyController;
  final TextEditingController valueController;

  void dispose() {
    keyController.dispose();
    valueController.dispose();
  }
}
