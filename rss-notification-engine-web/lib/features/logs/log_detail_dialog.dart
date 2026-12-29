import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/i18n/app_i18n.dart';
import '../../core/models/notification_models.dart';
import '../../core/utils/file_picker_helper.dart';
import '../../shared/widgets/feedback_banner.dart';
import '../../shared/widgets/status_badge.dart';

class LogDetailDialog extends StatefulWidget {
  const LogDetailDialog({
    super.key,
    required this.apiClient,
    required this.log,
  });

  final NotificationApiClient apiClient;
  final NotificationLogModel log;

  @override
  State<LogDetailDialog> createState() => _LogDetailDialogState();
}

class _LogDetailDialogState extends State<LogDetailDialog> {
  final _overrideProviderController = TextEditingController();
  bool _replaying = false;
  String? _error;

  static final _dateFmt = DateFormat('dd/MM/yyyy HH:mm:ss');

  @override
  void dispose() {
    _overrideProviderController.dispose();
    super.dispose();
  }

  Future<void> _replay() async {
    setState(() {
      _replaying = true;
      _error = null;
    });

    try {
      await widget.apiClient.replayNotification(
        widget.log.id,
        overrideProviderCode: _overrideProviderController.text,
      );
      if (!mounted) return;
      Navigator.of(context).pop(true);
    } catch (ex) {
      if (!mounted) return;
      setState(() {
        _error = ex.toString();
        _replaying = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppStrings.of(context);
    final log = widget.log;
    final scheme = Theme.of(context).colorScheme;

    return AlertDialog(
      title: Row(
        children: [
          ChannelBadge(channel: log.channel),
          const SizedBox(width: 10),
          StatusBadge(status: log.status),
          const Spacer(),
          Text(
            s.attemptsLabel(log.attemptCount, log.maxAttempts),
            style: Theme.of(context).textTheme.labelMedium,
          ),
        ],
      ),
      content: SizedBox(
        width: 640,
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(2, 10, 8, 8),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (_error != null) ...[
                FeedbackBanner(message: _error!, isError: true),
                const SizedBox(height: 12),
              ],
              _InfoLine(label: 'ID', value: log.id),
              _InfoLine(label: 'Send ID', value: log.sendId),
              if (log.idempotencyKey != null)
                _InfoLine(label: 'Idempotency-Key', value: log.idempotencyKey!),
              _InfoLine(label: s.detailRecipient, value: log.destination),
              if (log.requestedProvider != null)
                _InfoLine(
                  label: s.detailRequestedProvider,
                  value: log.requestedProvider!,
                ),
              if (log.usedProvider != null)
                _InfoLine(
                  label: s.detailUsedProvider,
                  value: log.usedProvider!,
                ),
              if (log.providerMessageId != null)
                _InfoLine(
                  label: 'Provider Message ID',
                  value: log.providerMessageId!,
                ),
              if (log.createdAt != null)
                _InfoLine(
                  label: s.detailCreatedAt,
                  value: _dateFmt.format(log.createdAt!),
                ),
              if (log.sentAt != null)
                _InfoLine(
                  label: s.detailSentAt,
                  value: _dateFmt.format(log.sentAt!),
                ),
              if (log.deliveredAt != null)
                _InfoLine(
                  label: s.detailDeliveredAt,
                  value: _dateFmt.format(log.deliveredAt!),
                ),
              if (log.readAt != null)
                _InfoLine(
                  label: s.detailReadAt,
                  value: _dateFmt.format(log.readAt!),
                ),
              if (log.lastError != null && log.lastError!.isNotEmpty) ...[
                const SizedBox(height: 10),
                FeedbackBanner(
                  message: s.detailLastError(log.lastError!),
                  isError: true,
                ),
              ],
              const SizedBox(height: 14),
              const Divider(),
              const SizedBox(height: 10),
              Text(
                s.detailContentHeading,
                style: Theme.of(context).textTheme.titleSmall
                    ?.copyWith(fontWeight: FontWeight.w700),
              ),
              if (log.subject != null && log.subject!.isNotEmpty) ...[
                const SizedBox(height: 6),
                SelectableText(
                  s.detailSubjectLine(log.subject!),
                  style: const TextStyle(fontWeight: FontWeight.w600),
                ),
              ],
              const SizedBox(height: 8),
              Container(
                width: double.infinity,
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(
                  color: scheme.surfaceContainerHighest,
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(color: scheme.outlineVariant),
                ),
                child: SelectableText(log.body ?? s.noBodyPlaceholder),
              ),
              if (log.attachmentsCount > 0) ...[
                const SizedBox(height: 16),
                Text(
                  s.detailAttachmentsHeading(log.attachmentsCount),
                  style: Theme.of(context).textTheme.titleSmall
                      ?.copyWith(fontWeight: FontWeight.w700),
                ),
                const SizedBox(height: 8),
                if (log.attachments.isEmpty)
                  Text(
                    s.detailAttachmentsSummary(log.attachmentsCount),
                    style: Theme.of(context).textTheme.bodySmall,
                  )
                else
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: log.attachments.map((att) {
                      return Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 10,
                          vertical: 8,
                        ),
                        decoration: BoxDecoration(
                          color: scheme.surfaceContainerHighest,
                          borderRadius: BorderRadius.circular(8),
                          border: Border.all(color: scheme.outlineVariant),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Icon(
                              Icons.attach_file_rounded,
                              size: 16,
                              color: scheme.secondary,
                            ),
                            const SizedBox(width: 6),
                            Text(
                              '${att.filename} (${att.contentType} • ${formatFileSize(att.sizeBytes)})',
                              style: Theme.of(context).textTheme.bodySmall,
                            ),
                          ],
                        ),
                      );
                    }).toList(),
                  ),
              ],
              if (log.attempts.isNotEmpty) ...[
                const SizedBox(height: 16),
                Text(
                  s.detailAttemptsHeading(log.attempts.length),
                  style: Theme.of(context).textTheme.titleSmall
                      ?.copyWith(fontWeight: FontWeight.w700),
                ),
                const SizedBox(height: 8),
                for (final att in log.attempts)
                  Container(
                    margin: const EdgeInsets.only(bottom: 8),
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: scheme.surfaceContainerHighest,
                      borderRadius: BorderRadius.circular(10),
                      border: Border.all(
                        color: att.success
                            ? const Color(0xFF34D399).withValues(alpha: 0.45)
                            : scheme.error.withValues(alpha: 0.45),
                      ),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            Icon(
                              att.success
                                  ? Icons.check_circle_outline
                                  : Icons.error_outline,
                              size: 16,
                              color: att.success
                                  ? const Color(0xFF34D399)
                                  : scheme.error,
                            ),
                            const SizedBox(width: 8),
                            Expanded(
                              child: Text(
                                '#${att.attemptNumber} • ${att.providerCode} (${att.providerType.apiValue}) • ${att.durationMs}ms',
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontWeight: FontWeight.w700,
                                  fontSize: 12,
                                ),
                              ),
                            ),
                            if (att.attemptedAt != null) ...[
                              const SizedBox(width: 8),
                              Text(
                                _dateFmt.format(att.attemptedAt!),
                                style: Theme.of(context).textTheme.labelSmall,
                              ),
                            ],
                          ],
                        ),
                        if (att.errorMessage != null &&
                            att.errorMessage!.isNotEmpty) ...[
                          const SizedBox(height: 6),
                          SelectableText(
                            att.errorMessage!,
                            style: TextStyle(color: scheme.error, fontSize: 12),
                          ),
                        ],
                      ],
                    ),
                  ),
              ],
              if (log.webhookEvents.isNotEmpty) ...[
                const SizedBox(height: 16),
                Text(
                  s.detailWebhooksHeading(log.webhookEvents.length),
                  style: Theme.of(context).textTheme.titleSmall
                      ?.copyWith(fontWeight: FontWeight.w700),
                ),
                const SizedBox(height: 8),
                for (final evt in log.webhookEvents)
                  Container(
                    margin: const EdgeInsets.only(bottom: 8),
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: scheme.surfaceContainerHighest,
                      borderRadius: BorderRadius.circular(10),
                      border: Border.all(
                        color: scheme.primary.withValues(alpha: 0.35),
                      ),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Wrap(
                          spacing: 8,
                          runSpacing: 6,
                          crossAxisAlignment: WrapCrossAlignment.center,
                          children: [
                            Icon(
                              Icons.webhook_rounded,
                              size: 16,
                              color: scheme.primary,
                            ),
                            Text(
                              '${evt.providerCode} • ${evt.providerEvent}',
                              style: const TextStyle(
                                fontWeight: FontWeight.w700,
                                fontSize: 12,
                              ),
                            ),
                            if (evt.mappedStatus != null)
                              StatusBadge(status: evt.mappedStatus!),
                            if (evt.receivedAt != null)
                              Text(
                                _dateFmt.format(evt.receivedAt!),
                                style: Theme.of(context).textTheme.labelSmall,
                              ),
                          ],
                        ),
                        if (evt.detail != null && evt.detail!.isNotEmpty) ...[
                          const SizedBox(height: 6),
                          SelectableText(
                            evt.detail!,
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                        ],
                      ],
                    ),
                  ),
              ],
              if (log.status.canReplay) ...[
                const SizedBox(height: 16),
                const Divider(),
                const SizedBox(height: 12),
                TextField(
                  controller: _overrideProviderController,
                  decoration: InputDecoration(
                    labelText: s.replayOverrideLabel,
                    hintText: s.replayOverrideHint,
                  ),
                ),
              ],
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(context).pop(false),
          child: Text(s.close),
        ),
        if (log.status.canReplay)
          FilledButton.icon(
            onPressed: _replaying ? null : _replay,
            icon: _replaying
                ? const SizedBox(
                    width: 14,
                    height: 14,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.replay_rounded, size: 18),
            label: Text(s.replayActionBtn),
          ),
      ],
    );
  }
}

class _InfoLine extends StatelessWidget {
  const _InfoLine({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 6),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            width: 155,
            child: Text(
              '$label:',
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                color: scheme.onSurface.withValues(alpha: 0.65),
                fontWeight: FontWeight.w600,
              ),
            ),
          ),
          Expanded(
            child: SelectableText(
              value,
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ),
        ],
      ),
    );
  }
}
