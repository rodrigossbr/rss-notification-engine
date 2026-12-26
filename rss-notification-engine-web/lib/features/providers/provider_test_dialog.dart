import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/models/provider_models.dart';
import '../../shared/widgets/feedback_banner.dart';

class ProviderTestDialog extends StatefulWidget {
  const ProviderTestDialog({
    super.key,
    required this.apiClient,
    required this.provider,
  });

  final NotificationApiClient apiClient;
  final ProviderConfigModel provider;

  @override
  State<ProviderTestDialog> createState() => _ProviderTestDialogState();
}

class _ProviderTestDialogState extends State<ProviderTestDialog> {
  final _formKey = GlobalKey<FormState>();
  late final TextEditingController _destinationController;
  final _subjectController = TextEditingController(
    text: 'Teste de conectividade RSS Notification Engine',
  );
  final _messageController = TextEditingController(
    text: 'Mensagem de validação síncrona disparada pelo painel Flutter Web.',
  );

  bool _sending = false;
  String? _error;
  ProviderTestResult? _result;

  @override
  void initState() {
    super.initState();
    _destinationController = TextEditingController(
      text: widget.provider.channel.destinationHint,
    );
  }

  @override
  void dispose() {
    _destinationController.dispose();
    _subjectController.dispose();
    _messageController.dispose();
    super.dispose();
  }

  Future<void> _runTest() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _sending = true;
      _error = null;
      _result = null;
    });

    try {
      final res = await widget.apiClient.testProvider(
        code: widget.provider.code,
        destination: _destinationController.text,
        subject: _subjectController.text,
        message: _messageController.text,
      );
      if (!mounted) return;
      setState(() {
        _result = res;
        _sending = false;
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() {
        _error = ex.toString();
        _sending = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return AlertDialog(
      title: Row(
        children: [
          const Icon(Icons.bolt_rounded),
          const SizedBox(width: 8),
          Expanded(
            child: Text(
              'Testar Provedor: ${widget.provider.code}',
              overflow: TextOverflow.ellipsis,
            ),
          ),
        ],
      ),
      content: SizedBox(
        width: 500,
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(2, 10, 4, 8),
          child: Form(
            key: _formKey,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  'Dispara um envio síncrono diretamente pelo adaptador ${widget.provider.type.label} (${widget.provider.channel.label}), sem passar pela fila RabbitMQ.',
                  style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: scheme.onSurface.withValues(alpha: 0.72),
                  ),
                ),
                const SizedBox(height: 16),
                TextFormField(
                  controller: _destinationController,
                  decoration: InputDecoration(
                    labelText: 'Destino *',
                    hintText: widget.provider.channel.destinationHint,
                  ),
                  validator: (v) => (v == null || v.trim().isEmpty)
                      ? 'Informe o destino'
                      : null,
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: _subjectController,
                  decoration: const InputDecoration(
                    labelText: 'Assunto / Título (opcional)',
                  ),
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: _messageController,
                  maxLines: 3,
                  decoration: const InputDecoration(
                    labelText: 'Mensagem de teste *',
                  ),
                  validator: (v) => (v == null || v.trim().isEmpty)
                      ? 'Informe a mensagem'
                      : null,
                ),
                if (_error != null) ...[
                  const SizedBox(height: 14),
                  FeedbackBanner(message: _error!, isError: true),
                ],
                if (_result != null) ...[
                  const SizedBox(height: 14),
                  Container(
                    width: double.infinity,
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(
                      color: const Color(0xFF10B981).withValues(alpha: 0.14),
                      borderRadius: BorderRadius.circular(10),
                      border: Border.all(
                        color: const Color(0xFF34D399).withValues(alpha: 0.45),
                      ),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Row(
                          children: [
                            Icon(
                              Icons.check_circle,
                              color: Color(0xFF34D399),
                              size: 18,
                            ),
                            SizedBox(width: 8),
                            Text(
                              'Envio de teste bem-sucedido!',
                              style: TextStyle(
                                fontWeight: FontWeight.w700,
                                color: Color(0xFF34D399),
                              ),
                            ),
                          ],
                        ),
                        if (_result!.providerMessageId != null) ...[
                          const SizedBox(height: 8),
                          SelectableText(
                            'Message ID: ${_result!.providerMessageId}',
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                        ],
                        if (_result!.rawResponse != null &&
                            _result!.rawResponse!.isNotEmpty) ...[
                          const SizedBox(height: 4),
                          SelectableText(
                            'Resposta: ${_result!.rawResponse}',
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                        ],
                      ],
                    ),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('Fechar'),
        ),
        FilledButton.icon(
          onPressed: _sending ? null : _runTest,
          icon: _sending
              ? const SizedBox(
                  width: 14,
                  height: 14,
                  child: CircularProgressIndicator(strokeWidth: 2),
                )
              : const Icon(Icons.play_arrow_rounded, size: 18),
          label: const Text('Disparar Teste'),
        ),
      ],
    );
  }
}
