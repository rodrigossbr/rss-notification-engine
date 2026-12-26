import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/config/app_config.dart';
import '../../core/models/enums.dart';
import '../../core/models/notification_models.dart';
import '../../core/models/provider_models.dart';
import '../../core/utils/file_picker_helper.dart';
import '../../shared/widgets/feedback_banner.dart';
import '../../shared/widgets/status_badge.dart';

class SendNotificationPage extends StatefulWidget {
  const SendNotificationPage({
    super.key,
    required this.apiClient,
    required this.onOpenLogs,
    this.filePickerOverride,
  });

  final NotificationApiClient apiClient;
  final VoidCallback onOpenLogs;
  final Future<List<NotificationAttachmentPayload>> Function()?
  filePickerOverride;

  @override
  State<SendNotificationPage> createState() => _SendNotificationPageState();
}

class _SendNotificationPageState extends State<SendNotificationPage> {
  final _formKey = GlobalKey<FormState>();

  NotificationChannel _channel = NotificationChannel.email;
  String? _selectedProviderCode;
  bool _isHtml = false;
  int _maxAttempts = 3;

  static const int _maxDestinations = 100;
  final List<String> _destinations = [];
  final _destinationInputController = TextEditingController();
  final _destinationFocusNode = FocusNode();
  final _subjectController = TextEditingController();
  final _bodyController = TextEditingController();
  final _idempotencyController = TextEditingController();

  static const int _maxAttachments = 5;
  static const int _maxAttachmentBytes = 5 * 1024 * 1024;
  static const int _maxTotalAttachmentBytes = 8 * 1024 * 1024;

  final List<_MetadataRow> _metadataRows = [];
  final List<NotificationAttachmentPayload> _attachments = [];

  ProviderCatalogModel? _catalog;
  List<ProviderConfigModel> _providers = const [];
  bool _loadingProviders = true;
  bool _pickingFiles = false;
  bool _submitting = false;
  String? _error;
  List<NotificationAccepted> _acceptedResults = const [];

  @override
  void initState() {
    super.initState();
    _destinationFocusNode.addListener(_onDestinationFocusChanged);
    _loadProviders();
  }

  void _onDestinationFocusChanged() {
    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    _destinationFocusNode.removeListener(_onDestinationFocusChanged);
    _destinationInputController.dispose();
    _destinationFocusNode.dispose();
    _subjectController.dispose();
    _bodyController.dispose();
    _idempotencyController.dispose();
    for (final row in _metadataRows) {
      row.dispose();
    }
    super.dispose();
  }

  void _addDestinationsFromRaw(String raw, {bool keepFocus = false}) {
    final tokens = raw
        .split(RegExp(r'[\r\n,;]+'))
        .map((e) => e.trim())
        .where((e) => e.isNotEmpty)
        .toList();
    if (tokens.isEmpty) {
      _destinationInputController.clear();
      return;
    }

    var limitReached = false;
    setState(() {
      for (final token in tokens) {
        if (_destinations.length >= _maxDestinations) {
          limitReached = true;
          break;
        }
        final exists = _destinations.any(
          (d) => d.toLowerCase() == token.toLowerCase(),
        );
        if (!exists) {
          _destinations.add(token);
        }
      }
      _destinationInputController.clear();
    });

    if (limitReached && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Limite máximo de $_maxDestinations destinatários atingido.'),
        ),
      );
    }
    if (keepFocus) {
      _destinationFocusNode.requestFocus();
    }
  }

  void _onDestinationInputChanged(String value) {
    if (value.contains(',') || value.contains(';') || value.contains('\n')) {
      _addDestinationsFromRaw(value, keepFocus: true);
    }
  }

  int get _effectiveDestinationCount {
    final pending = _destinationInputController.text.trim();
    if (pending.isEmpty) return _destinations.length;
    final pendingTokens = pending
        .split(RegExp(r'[\r\n,;]+'))
        .map((e) => e.trim())
        .where((e) => e.isNotEmpty)
        .where(
          (t) => !_destinations.any((d) => d.toLowerCase() == t.toLowerCase()),
        )
        .length;
    return _destinations.length + pendingTokens;
  }

  Future<void> _loadProviders() async {
    setState(() => _loadingProviders = true);
    try {
      final results = await Future.wait([
        widget.apiClient.listProviders(),
        widget.apiClient.getProviderCatalog(),
      ]);
      if (!mounted) return;
      setState(() {
        _providers = results[0] as List<ProviderConfigModel>;
        _catalog = results[1] as ProviderCatalogModel;
        _loadingProviders = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() => _loadingProviders = false);
    }
  }

  List<ProviderConfigModel> get _channelProviders {
    return _providers
        .where((p) => p.channel == _channel && p.enabled)
        .toList()
      ..sort((a, b) => a.priority.compareTo(b.priority));
  }

  bool get _supportsSubject =>
      _channel == NotificationChannel.email ||
      _channel == NotificationChannel.push;

  bool get _channelSupportsAttachments {
    final catalog = _catalog;
    if (catalog != null) {
      for (final ch in catalog.channels) {
        if (ch.channel == _channel) return ch.attachmentsSupported;
      }
    }
    return _channel != NotificationChannel.sms;
  }

  bool _providerTypeSupportsAttachments(ProviderType type) {
    final catalogInfo = _catalog?.findType(type);
    if (catalogInfo != null) return catalogInfo.attachmentsSupported;
    return type != ProviderType.fcm && type != ProviderType.twilio;
  }

  ProviderConfigModel? get _selectedProvider {
    if (_selectedProviderCode == null) return null;
    for (final p in _channelProviders) {
      if (p.code == _selectedProviderCode) return p;
    }
    return null;
  }

  bool get _selectedProviderSupportsAttachments {
    if (!_channelSupportsAttachments) return false;
    final selected = _selectedProvider;
    if (selected != null) {
      return _providerTypeSupportsAttachments(selected.type);
    }
    final available = _channelProviders;
    if (available.isEmpty) return true;
    return available.any((p) => _providerTypeSupportsAttachments(p.type));
  }

  int get _totalAttachmentsBytes =>
      _attachments.fold<int>(0, (sum, att) => sum + att.sizeBytes);

  IconData _iconForMime(String? contentType) {
    final mime = (contentType ?? '').toLowerCase();
    if (mime.startsWith('image/')) return Icons.image_outlined;
    if (mime.startsWith('video/')) return Icons.videocam_outlined;
    if (mime.startsWith('audio/')) return Icons.audiotrack_outlined;
    if (mime == 'application/pdf') return Icons.picture_as_pdf_outlined;
    return Icons.insert_drive_file_outlined;
  }

  Future<void> _pickFiles() async {
    if (_pickingFiles || !_selectedProviderSupportsAttachments) return;
    setState(() => _pickingFiles = true);

    try {
      final picked = widget.filePickerOverride != null
          ? await widget.filePickerOverride!()
          : await pickAttachmentFiles();
      if (!mounted) return;

      final warnings = <String>[];
      var currentTotal = _totalAttachmentsBytes;

      for (final file in picked) {
        if (_attachments.length >= _maxAttachments) {
          warnings.add('Limite de $_maxAttachments arquivos atingido.');
          break;
        }
        if (file.sizeBytes <= 0 || file.contentBase64.isEmpty) {
          warnings.add('"${file.filename}" está vazio e foi ignorado.');
          continue;
        }
        if (file.sizeBytes > _maxAttachmentBytes) {
          warnings.add('"${file.filename}" excede 5 MB.');
          continue;
        }
        if (currentTotal + file.sizeBytes > _maxTotalAttachmentBytes) {
          warnings.add(
            '"${file.filename}" ultrapassaria o limite total de 8 MB.',
          );
          continue;
        }
        _attachments.add(file);
        currentTotal += file.sizeBytes;
      }

      setState(() => _pickingFiles = false);

      if (warnings.isNotEmpty && mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(warnings.join(' '))),
        );
      }
    } catch (ex) {
      if (!mounted) return;
      setState(() => _pickingFiles = false);
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Erro ao ler arquivo(s): $ex')),
      );
    }
  }

  Future<void> _submit() async {
    if (_destinationInputController.text.trim().isNotEmpty) {
      _addDestinationsFromRaw(_destinationInputController.text);
    }
    if (!_formKey.currentState!.validate()) return;

    final metadata = <String, String>{};
    for (final row in _metadataRows) {
      final k = row.keyController.text.trim();
      final v = row.valueController.text.trim();
      if (k.isNotEmpty) metadata[k] = v;
    }

    setState(() {
      _submitting = true;
      _error = null;
      _acceptedResults = const [];
    });

    try {
      final destinations = List<String>.unmodifiable(_destinations);
      final isBatch = destinations.length > 1;

      if (isBatch) {
        final payloads = destinations
            .map(
              (dest) => NotificationSendPayload(
                destination: dest,
                channel: _channel,
                providerCode: _selectedProviderCode,
                subject: _supportsSubject ? _subjectController.text : null,
                body: _bodyController.text,
                html: _channel == NotificationChannel.email && _isHtml,
                attachments: _selectedProviderSupportsAttachments
                    ? List.unmodifiable(_attachments)
                    : const [],
                metadata: metadata,
                maxAttempts: _maxAttempts,
              ),
            )
            .toList();

        final accepted = await widget.apiClient.sendBatch(payloads);
        if (!mounted) return;
        setState(() {
          _acceptedResults = accepted;
          _submitting = false;
        });
      } else {
        final payload = NotificationSendPayload(
          destination: destinations.first,
          channel: _channel,
          providerCode: _selectedProviderCode,
          subject: _supportsSubject ? _subjectController.text : null,
          body: _bodyController.text,
          html: _channel == NotificationChannel.email && _isHtml,
          attachments: _selectedProviderSupportsAttachments
              ? List.unmodifiable(_attachments)
              : const [],
          metadata: metadata,
          maxAttempts: _maxAttempts,
        );

        final accepted = await widget.apiClient.sendNotification(
          payload,
          idempotencyKeyHeader: _idempotencyController.text,
        );
        if (!mounted) return;
        setState(() {
          _acceptedResults = [accepted];
          _submitting = false;
        });
      }

      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(
              isBatch
                  ? '${_acceptedResults.length} notificações enfileiradas no RabbitMQ!'
                  : 'Notificação aceita e enfileirada no RabbitMQ!',
            ),
          ),
        );
      }
    } catch (ex) {
      if (!mounted) return;
      setState(() {
        _error = ex.toString();
        _submitting = false;
      });
    }
  }

  void _fillExample() {
    setState(() {
      _destinations.clear();
      _destinationInputController.clear();
      switch (_channel) {
        case NotificationChannel.email:
          _destinations.add('destinatario@exemplo.com');
          _subjectController.text = 'Bem-vindo ao RSS Notification Engine';
          _bodyController.text = _isHtml
              ? '<h2>Olá!</h2><p>Esta é uma notificação enviada via <strong>RSS Notification Engine</strong>.</p>'
              : 'Olá! Esta é uma notificação enviada via RSS Notification Engine.';
        case NotificationChannel.push:
          _destinations.add('rss-alerts');
          _subjectController.text = 'Alerta do Sistema';
          _bodyController.text = 'Deploy concluído com sucesso no ambiente!';
        case NotificationChannel.whatsapp:
          _destinations.add('+5551999999999');
          _bodyController.text =
              'Olá! Seu pedido #1024 foi confirmado e está em preparação.';
        case NotificationChannel.sms:
          _destinations.add('+5551999999999');
          _bodyController.text = 'Seu código de verificação RSS é 482910.';
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final availableProviders = _channelProviders;

    return SingleChildScrollView(
      padding: const EdgeInsets.all(24),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 960),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      'Adicione 1 ou mais destinatários — envios múltiplos são automaticamente despachados em lote.',
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                        color: scheme.onSurface.withValues(alpha: 0.72),
                      ),
                    ),
                  ),
                  const SizedBox(width: 12),
                  OutlinedButton.icon(
                    onPressed: _fillExample,
                    icon: const Icon(Icons.auto_fix_high_outlined, size: 18),
                    label: const Text('Preencher exemplo'),
                  ),
                ],
              ),
              const SizedBox(height: 18),
              if (_error != null) ...[
                FeedbackBanner(message: _error!, isError: true),
                const SizedBox(height: 18),
              ],
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(24),
                  child: Form(
                    key: _formKey,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          '1. Canal & Roteamento',
                          style: Theme.of(context).textTheme.titleSmall
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        const SizedBox(height: 12),
                        Wrap(
                          spacing: 10,
                          runSpacing: 10,
                          children: NotificationChannel.values.map((ch) {
                            final selected = ch == _channel;
                            return ChoiceChip(
                              selected: selected,
                              avatar: Icon(ch.icon, size: 18),
                              label: Text(ch.label),
                              onSelected: (_) {
                                final hadAttachments = _attachments.isNotEmpty;
                                setState(() {
                                  _channel = ch;
                                  _selectedProviderCode = null;
                                  if (ch != NotificationChannel.email) {
                                    _isHtml = false;
                                  }
                                  if (ch == NotificationChannel.sms) {
                                    _attachments.clear();
                                  }
                                });
                                if (ch == NotificationChannel.sms &&
                                    hadAttachments) {
                                  ScaffoldMessenger.of(context).showSnackBar(
                                    const SnackBar(
                                      content: Text(
                                        'Anexos removidos: o canal SMS não suporta envio de arquivos.',
                                      ),
                                    ),
                                  );
                                }
                              },
                            );
                          }).toList(),
                        ),
                        if (_channel == NotificationChannel.sms &&
                            (AppConfig.providersReadOnly ||
                                availableProviders.isEmpty ||
                                availableProviders.every(
                                  (p) => p.type == ProviderType.mock,
                                ))) ...[
                          const SizedBox(height: 14),
                          Container(
                            width: double.infinity,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 14,
                              vertical: 12,
                            ),
                            decoration: BoxDecoration(
                              color: const Color(
                                0xFFF59E0B,
                              ).withValues(alpha: 0.14),
                              borderRadius: BorderRadius.circular(10),
                              border: Border.all(
                                color: const Color(
                                  0xFFFBBF24,
                                ).withValues(alpha: 0.45),
                              ),
                            ),
                            child: Row(
                              children: [
                                Icon(
                                  Icons.warning_amber_rounded,
                                  color:
                                      Theme.of(context).brightness ==
                                          Brightness.dark
                                      ? const Color(0xFFFBBF24)
                                      : const Color(0xFFB45309),
                                  size: 20,
                                ),
                                const SizedBox(width: 12),
                                Expanded(
                                  child: Text(
                                    'Envio real de SMS indisponível nesta demonstração: não existe provedor 100% gratuito contínuo para SMS. O disparo será simulado via Mock e registrado normalmente no histórico.',
                                    style: Theme.of(
                                      context,
                                    ).textTheme.bodySmall,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                        const SizedBox(height: 18),
                        LayoutBuilder(
                          builder: (context, constraints) {
                            final wide = constraints.maxWidth >= 680;
                            final providerField =
                                DropdownButtonFormField<String?>(
                                  key: ValueKey(
                                    '${_channel.apiValue}-${availableProviders.length}',
                                  ),
                                  isExpanded: true,
                                  initialValue: availableProviders.any(
                                        (p) => p.code == _selectedProviderCode,
                                      )
                                      ? _selectedProviderCode
                                      : null,
                                  decoration: InputDecoration(
                                    labelText: 'Provedor (opcional)',
                                    helperText: _loadingProviders
                                        ? 'Carregando provedores...'
                                        : availableProviders.isEmpty
                                        ? 'Nenhum provedor ativo para ${_channel.label}'
                                        : 'Omita para usar prioridade e fallback automático',
                                  ),
                                  items: [
                                    const DropdownMenuItem<String?>(
                                      value: null,
                                      child: Text(
                                        'Automático (prioridade + fallback)',
                                        overflow: TextOverflow.ellipsis,
                                      ),
                                    ),
                                    ...availableProviders.map(
                                      (p) => DropdownMenuItem<String?>(
                                        value: p.code,
                                        child: Text(
                                          '${p.name} (${p.code}) • prio ${p.priority}',
                                          overflow: TextOverflow.ellipsis,
                                        ),
                                      ),
                                    ),
                                  ],
                                  onChanged: (value) => setState(
                                    () => _selectedProviderCode = value,
                                  ),
                                );

                            final attemptsField = DropdownButtonFormField<int>(
                              isExpanded: true,
                              initialValue: _maxAttempts,
                              decoration: const InputDecoration(
                                labelText: 'Máx. tentativas (retry)',
                                helperText: 'Backoff exponencial + DLQ',
                              ),
                              items: List.generate(
                                10,
                                (i) => DropdownMenuItem(
                                  value: i + 1,
                                  child: Text(
                                    '${i + 1} tentativa(s)',
                                    overflow: TextOverflow.ellipsis,
                                  ),
                                ),
                              ),
                              onChanged: (v) {
                                if (v != null) setState(() => _maxAttempts = v);
                              },
                            );

                            if (wide) {
                              return Row(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Expanded(flex: 3, child: providerField),
                                  const SizedBox(width: 16),
                                  Expanded(flex: 2, child: attemptsField),
                                ],
                              );
                            }
                            return Column(
                              children: [
                                providerField,
                                const SizedBox(height: 14),
                                attemptsField,
                              ],
                            );
                          },
                        ),
                        const SizedBox(height: 22),
                        const Divider(),
                        const SizedBox(height: 18),
                        Text(
                          '2. Destinatários & Conteúdo',
                          style: Theme.of(context).textTheme.titleSmall
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        const SizedBox(height: 14),
                        FormField<List<String>>(
                          validator: (_) {
                            if (_destinations.isEmpty &&
                                _destinationInputController.text
                                    .trim()
                                    .isEmpty) {
                              return 'Informe ao menos um destinatário';
                            }
                            if (_destinations.length > _maxDestinations) {
                              return 'O limite máximo é de $_maxDestinations destinatários';
                            }
                            return null;
                          },
                          builder: (fieldState) {
                            final hasError = fieldState.hasError;
                            return Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                InputDecorator(
                                  isFocused: _destinationFocusNode.hasFocus,
                                  decoration: InputDecoration(
                                    labelText:
                                        'Destinatários (${_channel.label})',
                                    prefixIcon: Icon(_channel.icon, size: 18),
                                    errorText: fieldState.errorText,
                                    helperText: hasError
                                        ? null
                                        : 'Digite e pressione Enter, vírgula ou ponto e vírgula para adicionar vários (até $_maxDestinations)',
                                    suffixIcon: Row(
                                      mainAxisSize: MainAxisSize.min,
                                      children: [
                                        if (_destinations.length > 1)
                                          TextButton(
                                            onPressed: () {
                                              setState(_destinations.clear);
                                              fieldState.didChange(
                                                _destinations,
                                              );
                                            },
                                            child: const Text('Limpar'),
                                          ),
                                        IconButton(
                                          tooltip: 'Adicionar destinatário',
                                          icon: const Icon(
                                            Icons.add_circle_outline,
                                            size: 20,
                                          ),
                                          onPressed: () {
                                            _addDestinationsFromRaw(
                                              _destinationInputController.text,
                                              keepFocus: true,
                                            );
                                            fieldState.didChange(_destinations);
                                          },
                                        ),
                                      ],
                                    ),
                                  ),
                                  child: Wrap(
                                    spacing: 8,
                                    runSpacing: 6,
                                    crossAxisAlignment:
                                        WrapCrossAlignment.center,
                                    children: [
                                      for (
                                        var i = 0;
                                        i < _destinations.length;
                                        i++
                                      )
                                        InputChip(
                                          avatar: Icon(_channel.icon, size: 15),
                                          label: Text(_destinations[i]),
                                          onDeleted: () {
                                            setState(
                                              () => _destinations.removeAt(i),
                                            );
                                            fieldState.didChange(_destinations);
                                          },
                                          visualDensity: VisualDensity.compact,
                                        ),
                                      ConstrainedBox(
                                        constraints: const BoxConstraints(
                                          minWidth: 180,
                                          maxWidth: 320,
                                        ),
                                        child: TextField(
                                          key: const Key(
                                            'destination-chip-input',
                                          ),
                                          controller:
                                              _destinationInputController,
                                          focusNode: _destinationFocusNode,
                                          decoration: InputDecoration(
                                            isDense: true,
                                            filled: false,
                                            border: InputBorder.none,
                                            enabledBorder: InputBorder.none,
                                            focusedBorder: InputBorder.none,
                                            contentPadding:
                                                const EdgeInsets.symmetric(
                                                  vertical: 6,
                                                ),
                                            hintText: _destinations.isEmpty
                                                ? _channel.destinationHint
                                                : 'Adicionar outro...',
                                          ),
                                          onChanged: (value) {
                                            _onDestinationInputChanged(value);
                                            fieldState.didChange(_destinations);
                                          },
                                          onSubmitted: (value) {
                                            _addDestinationsFromRaw(
                                              value,
                                              keepFocus: true,
                                            );
                                            fieldState.didChange(_destinations);
                                          },
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                                if (_destinations.isNotEmpty) ...[
                                  const SizedBox(height: 6),
                                  Text(
                                    _destinations.length == 1
                                        ? '1 destinatário (envio único)'
                                        : '${_destinations.length}/$_maxDestinations destinatários (envio em lote automático)',
                                    style: Theme.of(context)
                                        .textTheme
                                        .labelSmall
                                        ?.copyWith(color: scheme.secondary),
                                  ),
                                ],
                              ],
                            );
                          },
                        ),
                        if (_effectiveDestinationCount <= 1) ...[
                          const SizedBox(height: 14),
                          TextFormField(
                            controller: _idempotencyController,
                            decoration: const InputDecoration(
                              labelText: 'Idempotency-Key (opcional)',
                              hintText: 'Ex.: pedido-1024-confirmacao',
                              helperText:
                                  'Evita envios duplicados se a mesma requisição for reenviada',
                            ),
                          ),
                        ],
                        if (_supportsSubject) ...[
                          const SizedBox(height: 14),
                          TextFormField(
                            controller: _subjectController,
                            decoration: InputDecoration(
                              labelText: _channel == NotificationChannel.email
                                  ? 'Assunto'
                                  : 'Título do Push',
                              hintText: 'Ex.: Atualização da sua conta',
                            ),
                          ),
                        ],
                        if (_channel == NotificationChannel.email) ...[
                          const SizedBox(height: 10),
                          SwitchListTile(
                            contentPadding: EdgeInsets.zero,
                            title: const Text('Corpo em HTML'),
                            subtitle: const Text(
                              'Ative para enviar marcação HTML pronta no e-mail',
                            ),
                            value: _isHtml,
                            onChanged: (v) => setState(() => _isHtml = v),
                          ),
                        ],
                        const SizedBox(height: 12),
                        TextFormField(
                          controller: _bodyController,
                          maxLines: 6,
                          decoration: InputDecoration(
                            labelText: _isHtml
                                ? 'Corpo HTML da mensagem'
                                : 'Corpo da mensagem',
                            hintText: 'Digite o conteúdo pronto para envio...',
                            alignLabelWithHint: true,
                          ),
                          validator: (v) => (v == null || v.trim().isEmpty)
                              ? 'O corpo da mensagem é obrigatório'
                              : null,
                        ),
                        const SizedBox(height: 20),
                        Row(
                          children: [
                            Text(
                              'Anexos (arquivos)',
                              style: Theme.of(context).textTheme.labelLarge
                                  ?.copyWith(fontWeight: FontWeight.w600),
                            ),
                            if (_attachments.isNotEmpty) ...[
                              const SizedBox(width: 8),
                              Text(
                                '${_attachments.length}/$_maxAttachments • ${formatFileSize(_totalAttachmentsBytes)} / 8 MB',
                                style: Theme.of(context).textTheme.labelSmall
                                    ?.copyWith(color: scheme.secondary),
                              ),
                            ],
                            const Spacer(),
                            if (_channelSupportsAttachments)
                              OutlinedButton.icon(
                                onPressed:
                                    (_pickingFiles ||
                                        !_selectedProviderSupportsAttachments ||
                                        _attachments.length >= _maxAttachments)
                                    ? null
                                    : _pickFiles,
                                icon: _pickingFiles
                                    ? const SizedBox(
                                        width: 14,
                                        height: 14,
                                        child: CircularProgressIndicator(
                                          strokeWidth: 2,
                                        ),
                                      )
                                    : const Icon(
                                        Icons.attach_file_rounded,
                                        size: 18,
                                      ),
                                label: const Text('Anexar arquivos'),
                              ),
                          ],
                        ),
                        const SizedBox(height: 6),
                        if (!_channelSupportsAttachments)
                          Text(
                            'O canal ${_channel.label} não suporta envio de arquivos anexos.',
                            style: Theme.of(context).textTheme.bodySmall
                                ?.copyWith(
                                  color: scheme.onSurface.withValues(
                                    alpha: 0.65,
                                  ),
                                ),
                          )
                        else if (!_selectedProviderSupportsAttachments)
                          Container(
                            width: double.infinity,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 10,
                            ),
                            decoration: BoxDecoration(
                              color: const Color(
                                0xFFF59E0B,
                              ).withValues(alpha: 0.14),
                              borderRadius: BorderRadius.circular(8),
                              border: Border.all(
                                color: const Color(
                                  0xFFFBBF24,
                                ).withValues(alpha: 0.45),
                              ),
                            ),
                            child: Row(
                              children: [
                                Icon(
                                  Icons.info_outline,
                                  size: 18,
                                  color:
                                      Theme.of(context).brightness ==
                                          Brightness.dark
                                      ? const Color(0xFFFBBF24)
                                      : const Color(0xFFB45309),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: Text(
                                    'O provedor selecionado (${_selectedProvider?.type.label ?? _channel.label}) não suporta upload direto de arquivos. Selecione um provedor compatível (ex.: SMTP, Resend, Meta WhatsApp, Evolution API ou ntfy).',
                                    style: Theme.of(
                                      context,
                                    ).textTheme.bodySmall,
                                  ),
                                ),
                              ],
                            ),
                          )
                        else if (_attachments.isEmpty)
                          Text(
                            'Suportado em E-mail (SMTP/Resend), WhatsApp (Meta/Evolution) e Push (ntfy). Até $_maxAttachments arquivos, máx. 5 MB por arquivo e 8 MB no total.',
                            style: Theme.of(context).textTheme.bodySmall
                                ?.copyWith(
                                  color: scheme.onSurface.withValues(
                                    alpha: 0.65,
                                  ),
                                ),
                          )
                        else
                          Wrap(
                            spacing: 8,
                            runSpacing: 8,
                            children: [
                              for (var i = 0; i < _attachments.length; i++)
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 10,
                                    vertical: 6,
                                  ),
                                  decoration: BoxDecoration(
                                    color: scheme.surfaceContainerHighest,
                                    borderRadius: BorderRadius.circular(8),
                                    border: Border.all(
                                      color: scheme.outlineVariant,
                                    ),
                                  ),
                                  child: Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      Icon(
                                        _iconForMime(
                                          _attachments[i].contentType,
                                        ),
                                        size: 16,
                                        color: scheme.secondary,
                                      ),
                                      const SizedBox(width: 6),
                                      ConstrainedBox(
                                        constraints: const BoxConstraints(
                                          maxWidth: 260,
                                        ),
                                        child: Text(
                                          '${_attachments[i].filename} (${formatFileSize(_attachments[i].sizeBytes)})',
                                          overflow: TextOverflow.ellipsis,
                                          style: Theme.of(
                                            context,
                                          ).textTheme.labelMedium,
                                        ),
                                      ),
                                      const SizedBox(width: 4),
                                      InkWell(
                                        borderRadius: BorderRadius.circular(12),
                                        onTap: () {
                                          setState(
                                            () => _attachments.removeAt(i),
                                          );
                                        },
                                        child: const Padding(
                                          padding: EdgeInsets.all(2),
                                          child: Icon(
                                            Icons.close_rounded,
                                            size: 16,
                                          ),
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                            ],
                          ),
                        const SizedBox(height: 20),
                        Row(
                          children: [
                            Text(
                              'Metadados extras (opcional)',
                              style: Theme.of(context).textTheme.labelLarge
                                  ?.copyWith(fontWeight: FontWeight.w600),
                            ),
                            const Spacer(),
                            TextButton.icon(
                              onPressed: () {
                                setState(
                                  () => _metadataRows.add(_MetadataRow()),
                                );
                              },
                              icon: const Icon(Icons.add, size: 18),
                              label: const Text('Adicionar chave'),
                            ),
                          ],
                        ),
                        if (_metadataRows.isEmpty)
                          Text(
                            'Ex.: priority/tags para ntfy ou chaves customizadas para FCM/Webhook.',
                            style: Theme.of(context).textTheme.bodySmall
                                ?.copyWith(
                                  color: scheme.onSurface.withValues(
                                    alpha: 0.65,
                                  ),
                                ),
                          )
                        else
                          for (var i = 0; i < _metadataRows.length; i++) ...[
                            const SizedBox(height: 8),
                            Row(
                              children: [
                                Expanded(
                                  child: TextField(
                                    controller: _metadataRows[i].keyController,
                                    decoration: const InputDecoration(
                                      labelText: 'Chave',
                                      hintText: 'priority',
                                    ),
                                  ),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                  child: TextField(
                                    controller:
                                        _metadataRows[i].valueController,
                                    decoration: const InputDecoration(
                                      labelText: 'Valor',
                                      hintText: 'high',
                                    ),
                                  ),
                                ),
                                IconButton(
                                  tooltip: 'Remover',
                                  onPressed: () {
                                    setState(() {
                                      final removed = _metadataRows.removeAt(i);
                                      removed.dispose();
                                    });
                                  },
                                  icon: const Icon(Icons.delete_outline),
                                ),
                              ],
                            ),
                          ],
                        const SizedBox(height: 24),
                        Row(
                          mainAxisAlignment: MainAxisAlignment.end,
                          children: [
                            FilledButton.icon(
                              onPressed: _submitting ? null : _submit,
                              icon: _submitting
                                  ? const SizedBox(
                                      width: 16,
                                      height: 16,
                                      child: CircularProgressIndicator(
                                        strokeWidth: 2,
                                      ),
                                    )
                                  : const Icon(Icons.send_rounded, size: 18),
                              label: Text(
                                _effectiveDestinationCount > 1
                                    ? 'Enfileirar ($_effectiveDestinationCount destinatários)'
                                    : 'Enfileirar Notificação',
                              ),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              if (_acceptedResults.isNotEmpty) ...[
                const SizedBox(height: 20),
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(20),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            const Icon(
                              Icons.check_circle,
                              color: Color(0xFF34D399),
                            ),
                            const SizedBox(width: 10),
                            Text(
                              'Aceito pela API (202 Accepted)',
                              style: Theme.of(context).textTheme.titleSmall
                                  ?.copyWith(fontWeight: FontWeight.w700),
                            ),
                            const Spacer(),
                            TextButton.icon(
                              onPressed: widget.onOpenLogs,
                              icon: const Icon(Icons.history, size: 18),
                              label: const Text('Acompanhar nos Logs'),
                            ),
                          ],
                        ),
                        const SizedBox(height: 12),
                        for (final item in _acceptedResults) ...[
                          Container(
                            margin: const EdgeInsets.only(bottom: 8),
                            padding: const EdgeInsets.all(12),
                            decoration: BoxDecoration(
                              color: scheme.surfaceContainerHighest,
                              borderRadius: BorderRadius.circular(10),
                              border: Border.all(color: scheme.outlineVariant),
                            ),
                            child: Wrap(
                              spacing: 12,
                              runSpacing: 8,
                              crossAxisAlignment: WrapCrossAlignment.center,
                              children: [
                                ChannelBadge(channel: item.channel),
                                StatusBadge(status: item.status),
                                SelectableText(
                                  item.destination,
                                  style: const TextStyle(
                                    fontWeight: FontWeight.w600,
                                  ),
                                ),
                                SelectableText(
                                  'ID: ${item.id}',
                                  style: Theme.of(context).textTheme.bodySmall,
                                ),
                              ],
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _MetadataRow {
  final TextEditingController keyController = TextEditingController();
  final TextEditingController valueController = TextEditingController();

  void dispose() {
    keyController.dispose();
    valueController.dispose();
  }
}
