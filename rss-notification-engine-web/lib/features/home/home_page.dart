import 'package:material_ui/material_ui.dart';

import '../../core/api/notification_api_client.dart';
import '../../core/config/app_config.dart';
import '../../core/models/enums.dart';
import '../../core/models/notification_models.dart';
import '../../core/models/provider_models.dart';
import '../../core/theme/app_theme.dart';
import '../../core/utils/url_launcher_helper.dart';
import '../../shared/widgets/feedback_banner.dart';

class HomePage extends StatefulWidget {
  const HomePage({
    super.key,
    required this.apiClient,
    required this.onNavigate,
  });

  final NotificationApiClient apiClient;
  final ValueChanged<int> onNavigate;

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  bool _loading = true;
  String? _error;
  NotificationStatsModel? _stats;
  List<ProviderConfigModel> _providers = const [];

  @override
  void initState() {
    super.initState();
    _loadData();
  }

  Future<void> _loadData() async {
    setState(() {
      _loading = true;
      _error = null;
    });

    try {
      final results = await Future.wait([
        widget.apiClient.getStats(),
        widget.apiClient.listProviders(),
      ]);
      if (!mounted) return;
      setState(() {
        _stats = results[0] as NotificationStatsModel;
        _providers = results[1] as List<ProviderConfigModel>;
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

  @override
  Widget build(BuildContext context) {
    final enabledProviders = _providers.where((p) => p.enabled).length;

    return RefreshIndicator(
      onRefresh: _loadData,
      child: SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.all(24),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 1200),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                _HeroCard(
                  onSend: () => widget.onNavigate(1),
                  onProviders: () => widget.onNavigate(2),
                  onRefresh: _loadData,
                  swaggerUrl: AppConfig.showSwaggerLink
                      ? AppConfig.resolveSwaggerUrl(
                          widget.apiClient.baseUrlProvider(),
                        )
                      : null,
                  loading: _loading,
                ),
                const SizedBox(height: 20),
                if (_error != null) ...[
                  FeedbackBanner(
                    message: _error!,
                    isError: true,
                    actionLabel: 'Tentar novamente',
                    onAction: _loadData,
                  ),
                  const SizedBox(height: 20),
                ],
                if (_loading && _stats == null)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 48),
                    child: Center(child: CircularProgressIndicator()),
                  )
                else ...[
                  _KpiGrid(
                    total: _stats?.total ?? 0,
                    sent24h: _stats?.sentLast24Hours ?? 0,
                    failed24h: _stats?.failedLast24Hours ?? 0,
                    activeProviders: enabledProviders,
                    totalProviders: _providers.length,
                  ),
                  const SizedBox(height: 20),
                  LayoutBuilder(
                    builder: (context, constraints) {
                      final wide = constraints.maxWidth >= 820;
                      final cards = [
                        _BreakdownCard(
                          title: 'Envios por Canal',
                          icon: Icons.hub_outlined,
                          data: _stats?.byChannel ?? const {},
                          accentColor: AppBrand.brightBlue,
                        ),
                        _BreakdownCard(
                          title: 'Envios por Status',
                          icon: Icons.analytics_outlined,
                          data: _stats?.byStatus ?? const {},
                          accentColor: AppBrand.brightCyan,
                        ),
                        _BreakdownCard(
                          title: 'Envios por Provedor',
                          icon: Icons.dns_outlined,
                          data: _stats?.byProvider ?? const {},
                          accentColor: AppBrand.emerald,
                        ),
                      ];

                      if (wide) {
                        return Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            for (var i = 0; i < cards.length; i++) ...[
                              Expanded(child: cards[i]),
                              if (i < cards.length - 1)
                                const SizedBox(width: 16),
                            ],
                          ],
                        );
                      }

                      return Column(
                        children: [
                          for (var i = 0; i < cards.length; i++) ...[
                            cards[i],
                            if (i < cards.length - 1)
                              const SizedBox(height: 16),
                          ],
                        ],
                      );
                    },
                  ),
                  const SizedBox(height: 20),
                  _ArchitectureSummaryCard(
                    onLogs: () => widget.onNavigate(3),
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

class _HeroCard extends StatelessWidget {
  const _HeroCard({
    required this.onSend,
    required this.onProviders,
    required this.onRefresh,
    required this.loading,
    this.swaggerUrl,
  });

  final VoidCallback onSend;
  final VoidCallback onProviders;
  final VoidCallback onRefresh;
  final bool loading;
  final String? swaggerUrl;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final isDark = Theme.of(context).brightness == Brightness.dark;

    return Card(
      clipBehavior: Clip.antiAlias,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            height: 4,
            decoration: const BoxDecoration(gradient: AppBrand.brandGradient),
          ),
          Padding(
            padding: const EdgeInsets.all(24),
            child: LayoutBuilder(
              builder: (context, constraints) {
                final wide = constraints.maxWidth >= 740;
                final logoPanel = Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 20,
                    vertical: 16,
                  ),
                  decoration: BoxDecoration(
                    color: isDark
                        ? const Color(0xFF0B1426)
                        : const Color(0xFFF8FAFC),
                    borderRadius: BorderRadius.circular(14),
                    border: Border.all(
                      color: AppBrand.oceanCyan.withValues(alpha: 0.25),
                    ),
                  ),
                  child: Image.asset(
                    AppBrand.logoFullAsset,
                    width: wide ? 220 : 180,
                    fit: BoxFit.contain,
                  ),
                );

                final contentColumn = Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Flexible(
                          child: Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 10,
                              vertical: 4,
                            ),
                            decoration: BoxDecoration(
                              color: AppBrand.oceanCyan.withValues(alpha: 0.14),
                              borderRadius: BorderRadius.circular(20),
                              border: Border.all(
                                color: AppBrand.oceanCyan.withValues(
                                  alpha: 0.3,
                                ),
                              ),
                            ),
                            child: Text(
                              'Java 26 • Spring Boot 4 • RabbitMQ • MongoDB',
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(
                                color: isDark
                                    ? AppBrand.brightCyan
                                    : AppBrand.oceanCyan,
                                fontSize: 12,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(width: 8),
                        IconButton(
                          tooltip: 'Atualizar métricas',
                          onPressed: loading ? null : onRefresh,
                          icon: loading
                              ? const SizedBox(
                                  width: 18,
                                  height: 18,
                                  child: CircularProgressIndicator(
                                    strokeWidth: 2,
                                  ),
                                )
                              : const Icon(Icons.refresh),
                        ),
                      ],
                    ),
                    const SizedBox(height: 14),
                    Text(
                      'Hub Assíncrono de Notificações Multi-Canal',
                      style: Theme.of(context).textTheme.headlineSmall
                          ?.copyWith(fontWeight: FontWeight.w800),
                    ),
                    const SizedBox(height: 8),
                    Text(
                      'Centralize o disparo de E-mail, Push, WhatsApp e SMS com filas RabbitMQ, retry com backoff exponencial, Dead Letter Queue (DLQ) com replay, provedores gerenciados no MongoDB com criptografia AES-256-GCM e fallback automático por prioridade.',
                      style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: scheme.onSurface.withValues(alpha: 0.78),
                        height: 1.5,
                      ),
                    ),
                    const SizedBox(height: 20),
                    Wrap(
                      spacing: 12,
                      runSpacing: 12,
                      children: [
                        FilledButton.icon(
                          onPressed: onSend,
                          icon: const Icon(Icons.send_rounded, size: 18),
                          label: const Text('Enviar Notificação'),
                        ),
                        OutlinedButton.icon(
                          onPressed: onProviders,
                          icon: const Icon(
                            Icons.settings_input_component,
                            size: 18,
                          ),
                          label: const Text('Gerenciar Provedores'),
                        ),
                        if (swaggerUrl != null)
                          OutlinedButton.icon(
                            onPressed: () => openExternalUrl(swaggerUrl!),
                            icon: const Icon(
                              Icons.open_in_new_rounded,
                              size: 18,
                            ),
                            label: const Text('Swagger API'),
                          ),
                      ],
                    ),
                  ],
                );

                if (wide) {
                  return Row(
                    crossAxisAlignment: CrossAxisAlignment.center,
                    children: [
                      logoPanel,
                      const SizedBox(width: 24),
                      Expanded(child: contentColumn),
                    ],
                  );
                }

                return Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Center(child: logoPanel),
                    const SizedBox(height: 18),
                    contentColumn,
                  ],
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}

class _KpiGrid extends StatelessWidget {
  const _KpiGrid({
    required this.total,
    required this.sent24h,
    required this.failed24h,
    required this.activeProviders,
    required this.totalProviders,
  });

  final int total;
  final int sent24h;
  final int failed24h;
  final int activeProviders;
  final int totalProviders;

  @override
  Widget build(BuildContext context) {
    final items = [
      _KpiItem(
        label: 'Total de Notificações',
        value: '$total',
        subtitle: 'Registros acumulados',
        icon: Icons.all_inbox_rounded,
        color: AppBrand.brightBlue,
      ),
      _KpiItem(
        label: 'Entregues (24h)',
        value: '$sent24h',
        subtitle: 'Status SENT',
        icon: Icons.check_circle_outline,
        color: AppBrand.emerald,
      ),
      _KpiItem(
        label: 'Falhas / DLQ (24h)',
        value: '$failed24h',
        subtitle: 'Elegíveis para replay',
        icon: Icons.warning_amber_rounded,
        color: const Color(0xFFF87171),
      ),
      _KpiItem(
        label: 'Provedores Ativos',
        value: '$activeProviders / $totalProviders',
        subtitle: 'Persistidos no MongoDB',
        icon: Icons.dns_outlined,
        color: AppBrand.brightCyan,
      ),
    ];

    return LayoutBuilder(
      builder: (context, constraints) {
        final columns = constraints.maxWidth >= 900
            ? 4
            : constraints.maxWidth >= 560
            ? 2
            : 1;
        const spacing = 16.0;
        final cardWidth =
            (constraints.maxWidth - spacing * (columns - 1)) / columns;

        return Wrap(
          spacing: spacing,
          runSpacing: spacing,
          children: items
              .map((item) => SizedBox(width: cardWidth, child: item))
              .toList(),
        );
      },
    );
  }
}

class _KpiItem extends StatelessWidget {
  const _KpiItem({
    required this.label,
    required this.value,
    required this.subtitle,
    required this.icon,
    required this.color,
  });

  final String label;
  final String value;
  final String subtitle;
  final IconData icon;
  final Color color;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(18),
        child: Row(
          children: [
            Container(
              width: 44,
              height: 44,
              decoration: BoxDecoration(
                color: color.withValues(alpha: 0.14),
                borderRadius: BorderRadius.circular(12),
              ),
              child: Icon(icon, color: color, size: 22),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    label,
                    style: Theme.of(context).textTheme.labelMedium?.copyWith(
                      color: scheme.onSurface.withValues(alpha: 0.7),
                    ),
                    overflow: TextOverflow.ellipsis,
                  ),
                  const SizedBox(height: 4),
                  Text(
                    value,
                    style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                  Text(
                    subtitle,
                    style: Theme.of(context).textTheme.labelSmall?.copyWith(
                      color: scheme.onSurface.withValues(alpha: 0.58),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _BreakdownCard extends StatelessWidget {
  const _BreakdownCard({
    required this.title,
    required this.icon,
    required this.data,
    required this.accentColor,
  });

  final String title;
  final IconData icon;
  final Map<String, int> data;
  final Color accentColor;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final entries = data.entries.where((e) => e.value > 0).toList()
      ..sort((a, b) => b.value.compareTo(a.value));
    final maxVal = entries.isEmpty
        ? 1
        : entries.map((e) => e.value).reduce((a, b) => a > b ? a : b);

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(icon, size: 18, color: accentColor),
                const SizedBox(width: 8),
                Text(
                  title,
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 16),
            if (entries.isEmpty)
              Text(
                'Nenhum envio registrado ainda.',
                style: Theme.of(context).textTheme.bodySmall?.copyWith(
                  color: scheme.onSurface.withValues(alpha: 0.6),
                ),
              )
            else
              for (final entry in entries) ...[
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Flexible(
                      child: Text(
                        entry.key,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                          fontWeight: FontWeight.w600,
                        ),
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                    Text(
                      '${entry.value}',
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                ClipRRect(
                  borderRadius: BorderRadius.circular(6),
                  child: LinearProgressIndicator(
                    value: entry.value / maxVal,
                    minHeight: 7,
                    color: accentColor,
                    backgroundColor: scheme.surfaceContainerHighest,
                  ),
                ),
                const SizedBox(height: 12),
              ],
          ],
        ),
      ),
    );
  }
}

class _ArchitectureSummaryCard extends StatelessWidget {
  const _ArchitectureSummaryCard({required this.onLogs});

  final VoidCallback onLogs;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Icon(Icons.auto_awesome_outlined, color: scheme.primary),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    'Canais Suportados & Fluxo de Entrega',
                    overflow: TextOverflow.ellipsis,
                    style: Theme.of(context).textTheme.titleSmall?.copyWith(
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
                TextButton.icon(
                  onPressed: onLogs,
                  icon: const Icon(Icons.history, size: 18),
                  label: const Text('Ver histórico'),
                ),
              ],
            ),
            const SizedBox(height: 12),
            Wrap(
              spacing: 12,
              runSpacing: 12,
              children: NotificationChannel.values.map((ch) {
                return Container(
                  width: 260,
                  padding: const EdgeInsets.all(14),
                  decoration: BoxDecoration(
                    color: scheme.surfaceContainerHighest,
                    borderRadius: BorderRadius.circular(10),
                    border: Border.all(color: scheme.outlineVariant),
                  ),
                  child: Row(
                    children: [
                      Icon(ch.icon, color: scheme.primary),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              ch.label,
                              style: Theme.of(context).textTheme.titleSmall
                                  ?.copyWith(fontWeight: FontWeight.w700),
                            ),
                            Text(
                              'Ex.: ${ch.destinationHint}',
                              style: Theme.of(context).textTheme.labelSmall
                                  ?.copyWith(
                                    color: scheme.onSurface.withValues(
                                      alpha: 0.65,
                                    ),
                                  ),
                            ),
                          ],
                        ),
                      ),
                    ],
                  ),
                );
              }).toList(),
            ),
          ],
        ),
      ),
    );
  }
}
