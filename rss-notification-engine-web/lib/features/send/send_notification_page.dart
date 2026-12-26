import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/models/enums.dart';
import '../../core/models/notification_models.dart';
import '../../core/models/provider_models.dart';
import '../../shared/widgets/feedback_banner.dart';
import '../../shared/widgets/status_badge.dart';

class SendNotificationPage extends StatefulWidget {
  const SendNotificationPage({
    super.key,
    required this.apiClient,
    required this.onOpenLogs,
  });

  final NotificationApiClient apiClient;
  final VoidCallback onOpenLogs;

  @override
  State<SendNotificationPage> createState() => _SendNotificationPageState();
}

class _SendNotificationPageState extends State<SendNotificationPage> {
  final _formKey = GlobalKey<FormState>();

  bool _batchMode = false;
  NotificationChannel _channel = NotificationChannel.email;
  String? _selectedProviderCode;
  bool _isHtml = false;
  int _maxAttempts = 3;

  final _destinationController = TextEditingController();
  final _batchDestinationsController = TextEditingController();
  final _subjectController = TextEditingController();
  final _bodyController = TextEditingController();
  final _idempotencyController = TextEditingController();

  final List<_MetadataRow> _metadataRows = [];

  List<ProviderConfigModel> _providers = const [];
  bool _loadingProviders = true;
  bool _submitting = false;
  String? _error;
  List<NotificationAccepted> _acceptedResults = const [];

  @override
  void initState() {
    super.initState();
    _loadProviders();
  }

  @override
  void dispose() {
    _destinationController.dispose();
    _batchDestinationsController.dispose();
    _subjectController.dispose();
    _bodyController.dispose();
    _idempotencyController.dispose();
    for (final row in _metadataRows) {
      row.dispose();
    }
    super.dispose();
  }

  Future<void> _loadProviders() async {
    setState(() => _loadingProviders = true);
    try {
      final list = await widget.apiClient.listProviders();
      if (!mounted) return;
      setState(() {
        _providers = list;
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

  Future<void> _submit() async {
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
      if (_batchMode) {
        final destinations = _batchDestinationsController.text
            .split(RegExp(r'[\r\n,;]+'))
            .map((e) => e.trim())
            .where((e) => e.isNotEmpty)
            .toList();

        if (destinations.isEmpty) {
          throw Exception('Informe pelo menos um destino (um por linha).');
        }
        if (destinations.length > 100) {
          throw Exception('O limite por lote é de 100 notificações.');
        }

        final payloads = destinations
            .map(
              (dest) => NotificationSendPayload(
                destination: dest,
                channel: _channel,
                providerCode: _selectedProviderCode,
                subject: _supportsSubject ? _subjectController.text : null,
                body: _bodyController.text,
                html: _channel == NotificationChannel.email && _isHtml,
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
          destination: _destinationController.text,
          channel: _channel,
          providerCode: _selectedProviderCode,
          subject: _supportsSubject ? _subjectController.text : null,
          body: _bodyController.text,
          html: _channel == NotificationChannel.email && _isHtml,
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
              _batchMode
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
      switch (_channel) {
        case NotificationChannel.email:
          _destinationController.text = 'destinatario@exemplo.com';
          _batchDestinationsController.text =
              'alice@exemplo.com\nbob@exemplo.com';
          _subjectController.text = 'Bem-vindo ao RSS Notification Engine';
          _bodyController.text = _isHtml
              ? '<h2>Olá!</h2><p>Esta é uma notificação enviada via <strong>RSS Notification Engine</strong>.</p>'
              : 'Olá! Esta é uma notificação enviada via RSS Notification Engine.';
        case NotificationChannel.push:
          _destinationController.text = 'rss-alerts';
          _batchDestinationsController.text = 'rss-alerts\nrss-ops';
          _subjectController.text = 'Alerta do Sistema';
          _bodyController.text = 'Deploy concluído com sucesso no ambiente!';
        case NotificationChannel.whatsapp:
          _destinationController.text = '+5551999999999';
          _batchDestinationsController.text =
              '+5551999999999\n+5551988888888';
          _bodyController.text =
              'Olá! Seu pedido #1024 foi confirmado e está em preparação.';
        case NotificationChannel.sms:
          _destinationController.text = '+5551999999999';
          _batchDestinationsController.text =
              '+5551999999999\n+5551988888888';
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
                  SegmentedButton<bool>(
                    segments: const [
                      ButtonSegment(
                        value: false,
                        icon: Icon(Icons.send_outlined, size: 18),
                        label: Text('Envio Único'),
                      ),
                      ButtonSegment(
                        value: true,
                        icon: Icon(Icons.layers_outlined, size: 18),
                        label: Text('Envio em Lote'),
                      ),
                    ],
                    selected: {_batchMode},
                    onSelectionChanged: (set) {
                      setState(() => _batchMode = set.first);
                    },
                  ),
                  const Spacer(),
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
                                setState(() {
                                  _channel = ch;
                                  _selectedProviderCode = null;
                                  if (ch != NotificationChannel.email) {
                                    _isHtml = false;
                                  }
                                });
                              },
                            );
                          }).toList(),
                        ),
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
                          '2. Destinatário & Conteúdo',
                          style: Theme.of(context).textTheme.titleSmall
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        const SizedBox(height: 14),
                        if (_batchMode)
                          TextFormField(
                            controller: _batchDestinationsController,
                            maxLines: 4,
                            decoration: InputDecoration(
                              labelText:
                                  'Destinatários (um por linha, até 100)',
                              hintText: _channel.destinationHint,
                              alignLabelWithHint: true,
                            ),
                            validator: (v) => (v == null || v.trim().isEmpty)
                                ? 'Informe ao menos um destinatário'
                                : null,
                          )
                        else
                          TextFormField(
                            controller: _destinationController,
                            decoration: InputDecoration(
                              labelText: 'Destinatário (${_channel.label})',
                              hintText: _channel.destinationHint,
                              prefixIcon: Icon(_channel.icon, size: 18),
                            ),
                            validator: (v) => (v == null || v.trim().isEmpty)
                                ? 'O destino é obrigatório'
                                : null,
                          ),
                        if (!_batchMode) ...[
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
                                _batchMode
                                    ? 'Enfileirar Lote'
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
