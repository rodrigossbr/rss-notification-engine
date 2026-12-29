import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/i18n/app_i18n.dart';
import '../../core/models/enums.dart';
import '../../core/models/notification_models.dart';
import '../../shared/widgets/feedback_banner.dart';
import '../../shared/widgets/status_badge.dart';
import 'log_detail_dialog.dart';

class LogsPage extends StatefulWidget {
  const LogsPage({super.key, required this.apiClient});

  final NotificationApiClient apiClient;

  @override
  State<LogsPage> createState() => _LogsPageState();
}

class _LogsPageState extends State<LogsPage> {
  static final _dateFmt = DateFormat('dd/MM/yyyy HH:mm:ss');

  final _destinationController = TextEditingController();
  final _sendIdController = TextEditingController();

  NotificationChannel? _channelFilter;
  NotificationStatus? _statusFilter;
  int _page = 0;

  bool _loading = true;
  String? _error;
  PagedResponse<NotificationLogModel>? _paged;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _destinationController.dispose();
    _sendIdController.dispose();
    super.dispose();
  }

  Future<void> _load({int? targetPage}) async {
    final pageToFetch = targetPage ?? _page;
    setState(() {
      _loading = true;
      _error = null;
      _page = pageToFetch;
    });

    try {
      final result = await widget.apiClient.searchLogs(
        channel: _channelFilter,
        status: _statusFilter,
        destination: _destinationController.text,
        sendId: _sendIdController.text,
        page: pageToFetch,
        size: 15,
      );
      if (!mounted) return;
      setState(() {
        _paged = result;
        _loading = false;
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() {
        _error = ex.toString();
        _loading = false;
      });
    }
  }

  void _clearFilters() {
    _destinationController.clear();
    _sendIdController.clear();
    setState(() {
      _channelFilter = null;
      _statusFilter = null;
    });
    _load(targetPage: 0);
  }

  Future<void> _openDetail(NotificationLogModel log) async {
    final replayed = await showDialog<bool>(
      context: context,
      barrierDismissible: !log.status.canReplay,
      builder: (_) => LogDetailDialog(apiClient: widget.apiClient, log: log),
    );
    if (replayed == true && mounted) {
      final s = AppStrings.of(context);
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(s.replayQueuedToast)));
      await _load();
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppStrings.of(context);
    final scheme = Theme.of(context).colorScheme;
    final items = _paged?.content ?? const <NotificationLogModel>[];
    final rawTotalPages = _paged?.totalPages ?? 1;
    final totalPages = rawTotalPages < 1 ? 1 : rawTotalPages;

    return RefreshIndicator(
      onRefresh: () => _load(),
      child: SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.all(24),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 1200),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Wrap(
                      spacing: 12,
                      runSpacing: 12,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        SizedBox(
                          width: 170,
                          child: DropdownButtonFormField<NotificationChannel?>(
                            key: ValueKey(
                              'ch-${_channelFilter?.apiValue}-${s.lang.code}',
                            ),
                            isExpanded: true,
                            initialValue: _channelFilter,
                            decoration: InputDecoration(
                              labelText: s.filterChannelLabel,
                            ),
                            items: [
                              DropdownMenuItem(
                                value: null,
                                child: Text(
                                  s.all,
                                  overflow: TextOverflow.ellipsis,
                                ),
                              ),
                              ...NotificationChannel.values.map(
                                (c) => DropdownMenuItem(
                                  value: c,
                                  child: Text(
                                    s.channelLabel(c),
                                    overflow: TextOverflow.ellipsis,
                                  ),
                                ),
                              ),
                            ],
                            onChanged: (v) {
                              setState(() => _channelFilter = v);
                              _load(targetPage: 0);
                            },
                          ),
                        ),
                        SizedBox(
                          width: 170,
                          child: DropdownButtonFormField<NotificationStatus?>(
                            key: ValueKey(
                              'st-${_statusFilter?.apiValue}-${s.lang.code}',
                            ),
                            isExpanded: true,
                            initialValue: _statusFilter,
                            decoration: InputDecoration(
                              labelText: s.filterStatusLabel,
                            ),
                            items: [
                              DropdownMenuItem(
                                value: null,
                                child: Text(
                                  s.all,
                                  overflow: TextOverflow.ellipsis,
                                ),
                              ),
                              ...NotificationStatus.values.map(
                                (st) => DropdownMenuItem(
                                  value: st,
                                  child: Text(
                                    s.statusLabel(st),
                                    overflow: TextOverflow.ellipsis,
                                  ),
                                ),
                              ),
                            ],
                            onChanged: (v) {
                              setState(() => _statusFilter = v);
                              _load(targetPage: 0);
                            },
                          ),
                        ),
                        SizedBox(
                          width: 230,
                          child: TextField(
                            controller: _destinationController,
                            decoration: InputDecoration(
                              labelText: s.filterDestLabel,
                              hintText: s.filterDestHint,
                            ),
                            onSubmitted: (_) => _load(targetPage: 0),
                          ),
                        ),
                        SizedBox(
                          width: 240,
                          child: TextField(
                            controller: _sendIdController,
                            decoration: InputDecoration(
                              labelText: 'Send ID (UUID)',
                              hintText: s.filterSendIdHint,
                            ),
                            onSubmitted: (_) => _load(targetPage: 0),
                          ),
                        ),
                        FilledButton.icon(
                          onPressed: _loading
                              ? null
                              : () => _load(targetPage: 0),
                          icon: const Icon(Icons.search, size: 18),
                          label: Text(s.filter),
                        ),
                        OutlinedButton(
                          onPressed: _loading ? null : _clearFilters,
                          child: Text(s.clear),
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 18),
                if (_error != null) ...[
                  FeedbackBanner(
                    message: _error!,
                    isError: true,
                    actionLabel: s.retry,
                    onAction: _load,
                  ),
                  const SizedBox(height: 18),
                ],
                if (_loading && _paged == null)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 48),
                    child: Center(child: CircularProgressIndicator()),
                  )
                else if (items.isEmpty)
                  EmptyStateView(
                    icon: Icons.history_toggle_off,
                    title: s.noLogsTitle,
                    subtitle: s.noLogsSub,
                  )
                else ...[
                  Card(
                    child: ListView.separated(
                      shrinkWrap: true,
                      physics: const NeverScrollableScrollPhysics(),
                      itemCount: items.length,
                      separatorBuilder: (_, _) => const Divider(height: 1),
                      itemBuilder: (context, index) {
                        final log = items[index];
                        return InkWell(
                          onTap: () => _openDetail(log),
                          child: Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 18,
                              vertical: 14,
                            ),
                            child: Row(
                              children: [
                                Expanded(
                                  child: Column(
                                    crossAxisAlignment:
                                        CrossAxisAlignment.start,
                                    children: [
                                      Wrap(
                                        spacing: 10,
                                        runSpacing: 6,
                                        crossAxisAlignment:
                                            WrapCrossAlignment.center,
                                        children: [
                                          ChannelBadge(channel: log.channel),
                                          StatusBadge(status: log.status),
                                          Text(
                                            log.destination,
                                            style: const TextStyle(
                                              fontWeight: FontWeight.w700,
                                            ),
                                          ),
                                          if (log.usedProvider != null)
                                            Text(
                                              'via ${log.usedProvider}',
                                              style: Theme.of(context)
                                                  .textTheme
                                                  .labelSmall
                                                  ?.copyWith(
                                                    color: scheme.primary,
                                                  ),
                                            ),
                                          if (log.attachmentsCount > 0)
                                            Container(
                                              padding:
                                                  const EdgeInsets.symmetric(
                                                    horizontal: 7,
                                                    vertical: 2,
                                                  ),
                                              decoration: BoxDecoration(
                                                color: scheme.secondary
                                                    .withValues(alpha: 0.14),
                                                borderRadius:
                                                    BorderRadius.circular(6),
                                              ),
                                              child: Row(
                                                mainAxisSize: MainAxisSize.min,
                                                children: [
                                                  Icon(
                                                    Icons.attach_file_rounded,
                                                    size: 12,
                                                    color: scheme.secondary,
                                                  ),
                                                  const SizedBox(width: 3),
                                                  Text(
                                                    s.attachmentsCountChip(
                                                      log.attachmentsCount,
                                                    ),
                                                    style: TextStyle(
                                                      fontSize: 11,
                                                      fontWeight:
                                                          FontWeight.w600,
                                                      color: scheme.secondary,
                                                    ),
                                                  ),
                                                ],
                                              ),
                                            ),
                                        ],
                                      ),
                                      const SizedBox(height: 6),
                                      Text(
                                        log.subject?.isNotEmpty == true
                                            ? '${log.subject} — ${log.body ?? ''}'
                                            : (log.body ??
                                                  s.noContentPlaceholder),
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: Theme.of(context)
                                            .textTheme
                                            .bodySmall
                                            ?.copyWith(
                                              color: scheme.onSurface
                                                  .withValues(alpha: 0.72),
                                            ),
                                      ),
                                      const SizedBox(height: 4),
                                      Text(
                                        '${log.createdAt != null ? _dateFmt.format(log.createdAt!) : '-'} • ${s.attemptsLabel(log.attemptCount, log.maxAttempts)}',
                                        style: Theme.of(context)
                                            .textTheme
                                            .labelSmall
                                            ?.copyWith(
                                              color: scheme.onSurface
                                                  .withValues(alpha: 0.55),
                                            ),
                                      ),
                                    ],
                                  ),
                                ),
                                const SizedBox(width: 12),
                                if (log.status.canReplay)
                                  Padding(
                                    padding: const EdgeInsets.only(right: 8),
                                    child: OutlinedButton.icon(
                                      onPressed: () => _openDetail(log),
                                      icon: const Icon(
                                        Icons.replay_rounded,
                                        size: 16,
                                      ),
                                      label: const Text('Replay'),
                                    ),
                                  ),
                                const Icon(Icons.chevron_right),
                              ],
                            ),
                          ),
                        );
                      },
                    ),
                  ),
                  const SizedBox(height: 14),
                  SizedBox(
                    width: double.infinity,
                    child: Wrap(
                      alignment: WrapAlignment.spaceBetween,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      spacing: 12,
                      runSpacing: 10,
                      children: [
                        Text(
                          s.paginationSummary(
                            _paged?.totalElements ?? 0,
                            _page + 1,
                            totalPages,
                          ),
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                        Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            OutlinedButton.icon(
                              onPressed: _page > 0 && !_loading
                                  ? () => _load(targetPage: _page - 1)
                                  : null,
                              icon: const Icon(Icons.chevron_left, size: 18),
                              label: Text(s.previousPage),
                            ),
                            const SizedBox(width: 8),
                            OutlinedButton.icon(
                              onPressed: _page + 1 < totalPages && !_loading
                                  ? () => _load(targetPage: _page + 1)
                                  : null,
                              icon: const Icon(Icons.chevron_right, size: 18),
                              label: Text(s.nextPage),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
