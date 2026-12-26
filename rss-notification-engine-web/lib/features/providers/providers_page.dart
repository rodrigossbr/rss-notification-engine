import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/models/enums.dart';
import '../../core/models/provider_models.dart';
import '../../shared/widgets/feedback_banner.dart';
import '../../shared/widgets/status_badge.dart';
import 'provider_form_dialog.dart';
import 'provider_test_dialog.dart';

class ProvidersPage extends StatefulWidget {
  const ProvidersPage({super.key, required this.apiClient});

  final NotificationApiClient apiClient;

  @override
  State<ProvidersPage> createState() => _ProvidersPageState();
}

class _ProvidersPageState extends State<ProvidersPage> {
  bool _loading = true;
  String? _error;
  NotificationChannel? _channelFilter;
  ProviderCatalogModel? _catalog;
  List<ProviderConfigModel> _providers = const [];

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });

    try {
      final results = await Future.wait([
        widget.apiClient.getProviderCatalog(),
        widget.apiClient.listProviders(channel: _channelFilter),
      ]);
      if (!mounted) return;
      final providers = (results[1] as List<ProviderConfigModel>)
        ..sort((a, b) => a.priority.compareTo(b.priority));
      setState(() {
        _catalog = results[0] as ProviderCatalogModel;
        _providers = providers;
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

  Future<void> _openForm([ProviderConfigModel? existing]) async {
    final catalog = _catalog;
    if (catalog == null) return;

    final saved = await showDialog<ProviderConfigModel>(
      context: context,
      barrierDismissible: false,
      builder: (_) => ProviderFormDialog(
        apiClient: widget.apiClient,
        catalog: catalog,
        existing: existing,
      ),
    );
    if (saved != null && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            existing == null
                ? 'Provedor "${saved.code}" cadastrado no MongoDB!'
                : 'Provedor "${saved.code}" atualizado!',
          ),
        ),
      );
      await _load();
    }
  }

  Future<void> _toggleStatus(ProviderConfigModel provider, bool enabled) async {
    try {
      await widget.apiClient.toggleProviderStatus(provider.code, enabled);
      await _load();
    } catch (ex) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Erro ao alterar status: $ex')),
      );
    }
  }

  Future<void> _deleteProvider(ProviderConfigModel provider) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Remover provedor'),
        content: Text(
          'Tem certeza que deseja excluir o provedor "${provider.name}" (${provider.code}) do MongoDB?',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(false),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(
              backgroundColor: Theme.of(ctx).colorScheme.error,
            ),
            onPressed: () => Navigator.of(ctx).pop(true),
            child: const Text('Excluir'),
          ),
        ],
      ),
    );

    if (confirmed != true) return;

    try {
      await widget.apiClient.deleteProvider(provider.code);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Provedor "${provider.code}" removido.')),
      );
      await _load();
    } catch (ex) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Erro ao remover: $ex')),
      );
    }
  }

  Future<void> _openTestDialog(ProviderConfigModel provider) async {
    await showDialog<void>(
      context: context,
      barrierDismissible: false,
      builder: (_) => ProviderTestDialog(
        apiClient: widget.apiClient,
        provider: provider,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return RefreshIndicator(
      onRefresh: _load,
      child: SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.all(24),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 1200),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Wrap(
                  spacing: 10,
                  runSpacing: 10,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    ChoiceChip(
                      selected: _channelFilter == null,
                      label: const Text('Todos os canais'),
                      onSelected: (_) {
                        setState(() => _channelFilter = null);
                        _load();
                      },
                    ),
                    ...NotificationChannel.values.map(
                      (ch) => ChoiceChip(
                        selected: _channelFilter == ch,
                        avatar: Icon(ch.icon, size: 16),
                        label: Text(ch.label),
                        onSelected: (_) {
                          setState(() => _channelFilter = ch);
                          _load();
                        },
                      ),
                    ),
                    const SizedBox(width: 8),
                    FilledButton.icon(
                      onPressed: _catalog == null ? null : () => _openForm(),
                      icon: const Icon(Icons.add, size: 18),
                      label: const Text('Novo Provedor'),
                    ),
                    IconButton(
                      tooltip: 'Atualizar lista',
                      onPressed: _loading ? null : _load,
                      icon: const Icon(Icons.refresh),
                    ),
                  ],
                ),
                const SizedBox(height: 18),
                if (_error != null) ...[
                  FeedbackBanner(
                    message: _error!,
                    isError: true,
                    actionLabel: 'Tentar novamente',
                    onAction: _load,
                  ),
                  const SizedBox(height: 18),
                ],
                if (_loading && _providers.isEmpty)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 48),
                    child: Center(child: CircularProgressIndicator()),
                  )
                else if (_providers.isEmpty)
                  EmptyStateView(
                    icon: Icons.dns_outlined,
                    title: 'Nenhum provedor cadastrado',
                    subtitle:
                        'Cadastre um provedor no MongoDB para habilitar envios neste canal.',
                    action: FilledButton.icon(
                      onPressed: _catalog == null ? null : () => _openForm(),
                      icon: const Icon(Icons.add),
                      label: const Text('Cadastrar Provedor'),
                    ),
                  )
                else
                  Column(
                    children: _providers.map((provider) {
                      return Padding(
                        padding: const EdgeInsets.only(bottom: 14),
                        child: Card(
                          child: Padding(
                            padding: const EdgeInsets.all(20),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Expanded(
                                      child: Wrap(
                                        spacing: 10,
                                        runSpacing: 8,
                                        crossAxisAlignment:
                                            WrapCrossAlignment.center,
                                        children: [
                                          Text(
                                            provider.name,
                                            style: Theme.of(context)
                                                .textTheme
                                                .titleMedium
                                                ?.copyWith(
                                                  fontWeight: FontWeight.w700,
                                                ),
                                          ),
                                          ChannelBadge(
                                            channel: provider.channel,
                                          ),
                                          Container(
                                            padding: const EdgeInsets.symmetric(
                                              horizontal: 8,
                                              vertical: 3,
                                            ),
                                            decoration: BoxDecoration(
                                              color: scheme
                                                  .surfaceContainerHighest,
                                              borderRadius:
                                                  BorderRadius.circular(6),
                                              border: Border.all(
                                                color: scheme.outlineVariant,
                                              ),
                                            ),
                                            child: Text(
                                              '${provider.type.apiValue} • ${provider.code}',
                                              style: Theme.of(context)
                                                  .textTheme
                                                  .labelSmall
                                                  ?.copyWith(
                                                    fontWeight: FontWeight.w600,
                                                  ),
                                            ),
                                          ),
                                          Container(
                                            padding: const EdgeInsets.symmetric(
                                              horizontal: 8,
                                              vertical: 3,
                                            ),
                                            decoration: BoxDecoration(
                                              color: scheme.primary.withValues(
                                                alpha: 0.12,
                                              ),
                                              borderRadius:
                                                  BorderRadius.circular(6),
                                            ),
                                            child: Text(
                                              'Prioridade ${provider.priority}',
                                              style: TextStyle(
                                                color: scheme.primary,
                                                fontSize: 11,
                                                fontWeight: FontWeight.w700,
                                              ),
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                    Switch(
                                      value: provider.enabled,
                                      onChanged: (v) =>
                                          _toggleStatus(provider, v),
                                    ),
                                  ],
                                ),
                                if (provider.description != null &&
                                    provider.description!.isNotEmpty) ...[
                                  const SizedBox(height: 6),
                                  Text(
                                    provider.description!,
                                    style: Theme.of(context).textTheme.bodySmall
                                        ?.copyWith(
                                          color: scheme.onSurface.withValues(
                                            alpha: 0.72,
                                          ),
                                        ),
                                  ),
                                ],
                                if (provider.settings.isNotEmpty) ...[
                                  const SizedBox(height: 12),
                                  Wrap(
                                    spacing: 8,
                                    runSpacing: 8,
                                    children: provider.settings.entries.map((
                                      entry,
                                    ) {
                                      return Container(
                                        padding: const EdgeInsets.symmetric(
                                          horizontal: 10,
                                          vertical: 5,
                                        ),
                                        decoration: BoxDecoration(
                                          color: scheme.surfaceContainerHighest,
                                          borderRadius: BorderRadius.circular(
                                            8,
                                          ),
                                        ),
                                        child: Text(
                                          '${entry.key}: ${entry.value}',
                                          style: Theme.of(context)
                                              .textTheme
                                              .labelSmall,
                                        ),
                                      );
                                    }).toList(),
                                  ),
                                ],
                                const SizedBox(height: 14),
                                if (_catalog?.findType(provider.type)?.webhookSupported == true) ...[
                                  Builder(
                                    builder: (context) {
                                      final baseUrl = widget.apiClient
                                          .baseUrlProvider()
                                          .trim()
                                          .replaceAll(RegExp(r'/+$'), '');
                                      final webhookUrl =
                                          '$baseUrl/v1/webhooks/${provider.code}';
                                      return Container(
                                        margin: const EdgeInsets.only(bottom: 12),
                                        padding: const EdgeInsets.symmetric(
                                          horizontal: 12,
                                          vertical: 8,
                                        ),
                                        decoration: BoxDecoration(
                                          color: scheme.secondary.withValues(
                                            alpha: 0.08,
                                          ),
                                          borderRadius: BorderRadius.circular(8),
                                          border: Border.all(
                                            color: scheme.secondary.withValues(
                                              alpha: 0.3,
                                            ),
                                          ),
                                        ),
                                        child: Row(
                                          children: [
                                            Icon(
                                              Icons.webhook_rounded,
                                              size: 16,
                                              color: scheme.secondary,
                                            ),
                                            const SizedBox(width: 8),
                                            Expanded(
                                              child: SelectableText(
                                                'Webhook: $webhookUrl',
                                                style: Theme.of(
                                                  context,
                                                ).textTheme.labelSmall,
                                              ),
                                            ),
                                            IconButton(
                                              tooltip: 'Copiar URL do webhook',
                                              visualDensity:
                                                  VisualDensity.compact,
                                              icon: const Icon(
                                                Icons.copy_rounded,
                                                size: 16,
                                              ),
                                              onPressed: () {
                                                Clipboard.setData(
                                                  ClipboardData(
                                                    text: webhookUrl,
                                                  ),
                                                );
                                                ScaffoldMessenger.of(
                                                  context,
                                                ).showSnackBar(
                                                  const SnackBar(
                                                    content: Text(
                                                      'URL de webhook copiada!',
                                                    ),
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
                                Wrap(
                                  spacing: 8,
                                  runSpacing: 8,
                                  children: [
                                    OutlinedButton.icon(
                                      onPressed: () => _openTestDialog(provider),
                                      icon: const Icon(
                                        Icons.bolt_rounded,
                                        size: 16,
                                      ),
                                      label: const Text('Testar envio'),
                                    ),
                                    OutlinedButton.icon(
                                      onPressed: () => _openForm(provider),
                                      icon: const Icon(
                                        Icons.edit_outlined,
                                        size: 16,
                                      ),
                                      label: const Text('Editar'),
                                    ),
                                    OutlinedButton.icon(
                                      style: OutlinedButton.styleFrom(
                                        foregroundColor: scheme.error,
                                      ),
                                      onPressed: () => _deleteProvider(provider),
                                      icon: const Icon(
                                        Icons.delete_outline,
                                        size: 16,
                                      ),
                                      label: const Text('Excluir'),
                                    ),
                                  ],
                                ),
                              ],
                            ),
                          ),
                        ),
                      );
                    }).toList(),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
