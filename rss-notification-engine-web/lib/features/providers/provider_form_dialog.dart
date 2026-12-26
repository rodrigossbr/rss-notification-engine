import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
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
    _type = ex?.type ??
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

  void _rebuildSettingControllers({Map<String, String> initialValues = const {}}) {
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
          ? await widget.apiClient.updateProvider(widget.existing!.code, payload)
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
    final scheme = Theme.of(context).colorScheme;
    final supportedTypes = widget.catalog.typesForChannel(_channel);
    final info = _typeInfo;

    return AlertDialog(
      title: Row(
        children: [
          Icon(widget.isEdit ? Icons.edit_outlined : Icons.add_circle_outline),
          const SizedBox(width: 10),
          Text(widget.isEdit ? 'Editar Provedor' : 'Novo Provedor'),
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
                            decoration: const InputDecoration(
                              labelText: 'Código único *',
                              hintText: 'ex.: resend-prod',
                            ),
                            validator: (v) => (v == null || v.trim().isEmpty)
                                ? 'Informe o código'
                                : null,
                          ),
                        ),
                        const SizedBox(width: 14),
                        Expanded(
                          child: TextFormField(
                            controller: _nameController,
                            decoration: const InputDecoration(
                              labelText: 'Nome amigável *',
                              hintText: 'ex.: Resend Produção',
                            ),
                            validator: (v) => (v == null || v.trim().isEmpty)
                                ? 'Informe o nome'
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
                            decoration: const InputDecoration(
                              labelText: 'Canal *',
                            ),
                            items: NotificationChannel.values
                                .map(
                                  (c) => DropdownMenuItem(
                                    value: c,
                                    child: Text(
                                      c.label,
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
                        key: ValueKey('${_channel.apiValue}-${_type.apiValue}'),
                        isExpanded: true,
                        initialValue: supportedTypes.any((t) => t.type == _type)
                            ? _type
                            : (supportedTypes.isNotEmpty
                                  ? supportedTypes.first.type
                                  : _type),
                        decoration: const InputDecoration(
                          labelText: 'Tipo / Estratégia *',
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
                      final codePreview = _codeController.text.trim().isEmpty
                          ? '<codigo-do-provedor>'
                          : _codeController.text.trim().toLowerCase();
                      final webhookUrl = '$baseUrl/v1/webhooks/$codePreview';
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
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    'Endpoint de Webhook de retorno (cadastre no painel do provedor):',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelSmall
                                        ?.copyWith(fontWeight: FontWeight.w700),
                                  ),
                                  const SizedBox(height: 2),
                                  SelectableText(
                                    webhookUrl,
                                    style: Theme.of(
                                      context,
                                    ).textTheme.bodySmall,
                                  ),
                                ],
                              ),
                            ),
                            IconButton(
                              tooltip: 'Copiar URL do webhook',
                              icon: const Icon(Icons.copy_rounded, size: 18),
                              onPressed: () {
                                Clipboard.setData(
                                  ClipboardData(text: webhookUrl),
                                );
                                ScaffoldMessenger.of(context).showSnackBar(
                                  const SnackBar(
                                    content: Text('URL de webhook copiada!'),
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
                        decoration: const InputDecoration(
                          labelText: 'Prioridade',
                          helperText: 'Menor = tenta 1º',
                        ),
                        validator: (v) {
                          final n = int.tryParse((v ?? '').trim());
                          if (n == null || n < 0) return 'Valor >= 0';
                          return null;
                        },
                      ),
                    ),
                    const SizedBox(width: 16),
                    Expanded(
                      child: SwitchListTile(
                        contentPadding: EdgeInsets.zero,
                        title: const Text('Habilitado'),
                        subtitle: const Text('Participa do roteamento/fallback'),
                        value: _enabled,
                        onChanged: (v) => setState(() => _enabled = v),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 18),
                TextFormField(
                  controller: _descriptionController,
                  decoration: const InputDecoration(
                    labelText: 'Descrição (opcional)',
                    hintText: 'Notas sobre o ambiente ou finalidade',
                  ),
                ),
                const SizedBox(height: 20),
                const Divider(),
                const SizedBox(height: 14),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        'Configurações do Provedor (${_type.apiValue})',
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.titleSmall?.copyWith(
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    TextButton.icon(
                      onPressed: () {
                        setState(() => _extraSettings.add(_CustomSettingRow()));
                      },
                      icon: const Icon(Icons.add, size: 18),
                      label: const Text('Campo extra'),
                    ),
                  ],
                ),
                if (widget.isEdit)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 12),
                    child: Text(
                      'Segredos já salvos aparecem mascarados (****). Mantenha mascarado ou vazio para preservar o valor criptografado no MongoDB.',
                      style: Theme.of(context).textTheme.labelSmall?.copyWith(
                        color: scheme.onSurface.withValues(alpha: 0.7),
                      ),
                    ),
                  ),
                if (_settingControllers.isEmpty && _extraSettings.isEmpty)
                  Text(
                    'Este tipo de provedor não exige chaves obrigatórias.',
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
                        final meta = _settingMeta(_type, key);

                        return TextFormField(
                          controller: entry.value,
                          obscureText: isSecret && obscured,
                          decoration: InputDecoration(
                            labelText:
                                '$key${isRequired ? ' *' : ' (opcional)'}${isSecret ? ' • criptografado' : ''}',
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
                                        () => _obscureSecret[key] = !obscured,
                                      );
                                    },
                                  )
                                : null,
                          ),
                          validator: (v) {
                            if (isRequired &&
                                !widget.isEdit &&
                                (v == null || v.trim().isEmpty)) {
                              return 'Campo obrigatório para ${_type.apiValue}';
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
                            decoration: const InputDecoration(
                              labelText: 'Chave extra',
                              hintText: 'ex.: auth / starttls',
                            ),
                          ),
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: TextField(
                            controller: _extraSettings[i].valueController,
                            decoration: const InputDecoration(
                              labelText: 'Valor',
                            ),
                          ),
                        ),
                        IconButton(
                          tooltip: 'Remover campo',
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
          child: const Text('Cancelar'),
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
          label: Text(widget.isEdit ? 'Atualizar' : 'Cadastrar'),
        ),
      ],
    );
  }
}

class _SettingMeta {
  const _SettingMeta({this.hint, required this.helper});

  final String? hint;
  final String helper;
}

_SettingMeta? _settingMeta(ProviderType type, String key) {
  switch (key) {
    case 'baseUrl':
      return switch (type) {
        ProviderType.resend => const _SettingMeta(
          hint: 'https://api.resend.com',
          helper:
              'Deixe vazio para usar https://api.resend.com (útil apenas para proxy ou mock).',
        ),
        ProviderType.ntfy => const _SettingMeta(
          hint: 'https://ntfy.sh',
          helper:
              'URL do servidor ntfy (ex.: https://ntfy.sh ou http://localhost:8090 no Docker).',
        ),
        ProviderType.fcm => const _SettingMeta(
          hint: 'https://fcm.googleapis.com',
          helper:
              'Deixe vazio para usar o endpoint oficial https://fcm.googleapis.com.',
        ),
        ProviderType.metaWhatsapp => const _SettingMeta(
          hint: 'https://graph.facebook.com',
          helper:
              'Deixe vazio para usar o endpoint oficial https://graph.facebook.com.',
        ),
        ProviderType.evolutionApi => const _SettingMeta(
          hint: 'https://sua-evolution.exemplo.com',
          helper: 'URL base onde sua instância da Evolution API está rodando.',
        ),
        ProviderType.twilio => const _SettingMeta(
          hint: 'https://api.twilio.com',
          helper:
              'Deixe vazio para usar o endpoint oficial https://api.twilio.com.',
        ),
        _ => const _SettingMeta(
          helper: 'URL base opcional para sobrescrever o endpoint padrão.',
        ),
      };
    case 'apiKey':
      return switch (type) {
        ProviderType.resend => const _SettingMeta(
          hint: 're_...',
          helper: 'Chave gerada em Resend → API Keys (permissão Sending access).',
        ),
        ProviderType.evolutionApi => const _SettingMeta(
          helper: 'Chave global ou da instância configurada na Evolution API.',
        ),
        _ => const _SettingMeta(helper: 'Chave de autenticação da API.'),
      };
    case 'from':
      return switch (type) {
        ProviderType.resend => const _SettingMeta(
          hint: 'onboarding@resend.dev',
          helper:
              'Remetente verificado. Sem domínio próprio, use onboarding@resend.dev.',
        ),
        _ => const _SettingMeta(
          hint: 'no-reply@seudominio.com',
          helper: 'Endereço de e-mail exibido como remetente.',
        ),
      };
    case 'host':
      return const _SettingMeta(
        hint: 'smtp-relay.brevo.com ou localhost',
        helper: 'Servidor SMTP (ex.: smtp.gmail.com, smtp-relay.brevo.com, localhost).',
      );
    case 'port':
      return const _SettingMeta(
        hint: '587 (STARTTLS), 465 (SSL) ou 1025 (Mailpit)',
        helper: 'Porta TCP do servidor SMTP.',
      );
    case 'username':
      return const _SettingMeta(
        helper: 'Usuário/login SMTP (obrigatório quando auth=true).',
      );
    case 'password':
      return const _SettingMeta(
        helper: 'Senha ou App Password / SMTP Key do servidor SMTP.',
      );
    case 'auth':
      return const _SettingMeta(
        hint: 'true ou false',
        helper: 'Ativa autenticação SMTP (true para Gmail/Brevo, false para Mailpit).',
      );
    case 'starttls':
      return const _SettingMeta(
        hint: 'true ou false',
        helper: 'Ativa criptografia STARTTLS (geralmente true na porta 587).',
      );
    case 'ssl':
      return const _SettingMeta(
        hint: 'true ou false',
        helper: 'Ativa SSL direto (geralmente true apenas na porta 465).',
      );
    case 'webhookSecret':
      return switch (type) {
        ProviderType.resend => const _SettingMeta(
          hint: 'whsec_...',
          helper:
              'Signing Secret do webhook no Resend para validar assinaturas Svix.',
        ),
        ProviderType.metaWhatsapp => const _SettingMeta(
          helper:
              'App Secret (Meta → Configurações → Básico) para validar X-Hub-Signature-256.',
        ),
        ProviderType.evolutionApi => const _SettingMeta(
          helper:
              'Token enviado nos headers apikey ou X-Webhook-Secret nos callbacks.',
        ),
        _ => const _SettingMeta(
          helper:
              'Segredo opcional validado nos headers X-Webhook-Secret ou X-Webhook-Signature.',
        ),
      };
    case 'webhookVerifyToken':
      return const _SettingMeta(
        hint: 'ex.: rss-meta-verify-2026',
        helper:
            'Token livre que você define aqui e repete na Meta para validar o GET hub.verify_token.',
      );
    case 'phoneNumberId':
      return const _SettingMeta(
        hint: 'ex.: 104829104829104',
        helper:
            'ID do número de telefone (WhatsApp → Configuração da API na Meta).',
      );
    case 'accessToken':
      return switch (type) {
        ProviderType.metaWhatsapp => const _SettingMeta(
          hint: 'EAAG...',
          helper: 'Token de acesso da Cloud API da Meta (temporário ou System User).',
        ),
        ProviderType.fcm => const _SettingMeta(
          helper: 'Token OAuth2 Bearer com escopo firebase.messaging.',
        ),
        ProviderType.ntfy => const _SettingMeta(
          hint: 'tk_...',
          helper: 'Token Bearer opcional caso seu tópico/servidor ntfy exija autenticação.',
        ),
        _ => const _SettingMeta(helper: 'Token de acesso Bearer do provedor.'),
      };
    case 'apiVersion':
      return const _SettingMeta(
        hint: 'v21.0',
        helper: 'Versão da Graph API da Meta. Deixe vazio para usar o padrão (v21.0).',
      );
    case 'projectId':
      return const _SettingMeta(
        hint: 'meu-projeto-firebase',
        helper: 'ID do projeto no Firebase Console (usado na URL do FCM HTTP v1).',
      );
    case 'defaultPriority':
      return const _SettingMeta(
        hint: 'min, low, default, high ou urgent',
        helper: 'Prioridade padrão das notificações push no ntfy.',
      );
    case 'instance':
      return const _SettingMeta(
        hint: 'ex.: principal',
        helper: 'Nome da instância conectada na Evolution API.',
      );
    case 'accountSid':
      return const _SettingMeta(
        hint: 'AC...',
        helper: 'Account SID disponível no painel inicial do Twilio.',
      );
    case 'authToken':
      return const _SettingMeta(
        helper: 'Auth Token do Twilio (usado no envio e para validar X-Twilio-Signature).',
      );
    case 'fromNumber':
      return const _SettingMeta(
        hint: '+15551234567',
        helper: 'Número remetente Twilio em formato E.164.',
      );
    case 'statusCallbackUrl':
      return const _SettingMeta(
        hint: 'https://sua-api/v1/webhooks/twilio-sms',
        helper:
            'URL pública enviada ao Twilio para receber callbacks de entrega (copie acima).',
      );
    case 'url':
      return const _SettingMeta(
        hint: 'https://seu-webhook.exemplo.com/notify',
        helper: 'Endpoint HTTP POST que receberá o JSON da notificação.',
      );
    case 'authHeader':
      return const _SettingMeta(
        hint: 'Authorization ou X-API-Key',
        helper: 'Nome do header de autenticação enviado no POST do webhook.',
      );
    case 'authValue':
      return const _SettingMeta(
        hint: 'Bearer seu-token',
        helper: 'Valor do header de autenticação enviado no POST do webhook.',
      );
    case 'simulateFailure':
      return const _SettingMeta(
        hint: 'true ou false',
        helper:
            'Se true, o Mock força erro proposital para testar retry, fallback e DLQ.',
      );
    default:
      return null;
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
