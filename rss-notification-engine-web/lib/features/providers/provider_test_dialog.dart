import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/i18n/app_i18n.dart';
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
  final _destinationController = TextEditingController();
  final _subjectController = TextEditingController();
  final _messageController = TextEditingController();

  bool _initialized = false;
  bool _sending = false;
  String? _error;
  ProviderTestResult? _result;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (!_initialized) {
      _initialized = true;
      final s = AppStrings.of(context);
      _destinationController.text = s.channelHint(widget.provider.channel);
      _subjectController.text = s.testSubjectDefault;
      _messageController.text = s.testMessageDefault;
    }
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
    final s = AppStrings.of(context);
    final scheme = Theme.of(context).colorScheme;
    return AlertDialog(
      title: Row(
        children: [
          const Icon(Icons.bolt_rounded),
          const SizedBox(width: 8),
          Expanded(
            child: Text(
              s.testProviderTitle(widget.provider.code),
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
                  s.testProviderDesc(
                    widget.provider.type.label,
                    s.channelLabel(widget.provider.channel),
                  ),
                  style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: scheme.onSurface.withValues(alpha: 0.72),
                  ),
                ),
                const SizedBox(height: 16),
                TextFormField(
                  controller: _destinationController,
                  decoration: InputDecoration(
                    labelText: s.testDestLabel,
                    hintText: s.channelHint(widget.provider.channel),
                  ),
                  validator: (v) =>
                      (v == null || v.trim().isEmpty) ? s.testDestError : null,
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: _subjectController,
                  decoration: InputDecoration(labelText: s.testSubjectLabel),
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: _messageController,
                  maxLines: 3,
                  decoration: InputDecoration(labelText: s.testMessageLabel),
                  validator: (v) => (v == null || v.trim().isEmpty)
                      ? s.testMessageError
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
                        Row(
                          children: [
                            const Icon(
                              Icons.check_circle,
                              color: Color(0xFF34D399),
                              size: 18,
                            ),
                            const SizedBox(width: 8),
                            Text(
                              s.testSuccessTitle,
                              style: const TextStyle(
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
                            s.testResponsePrefix(_result!.rawResponse!),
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
          child: Text(s.close),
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
          label: Text(s.runTestBtn),
        ),
      ],
    );
  }
}
