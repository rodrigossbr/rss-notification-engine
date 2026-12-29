import 'package:material_ui/material_ui.dart';

import '../../core/config/app_config.dart';
import '../../core/i18n/app_i18n.dart';
import '../../core/state/app_settings_controller.dart';
import '../../core/theme/app_theme.dart';
import '../../core/utils/url_launcher_helper.dart';

class NavDestinationItem {
  const NavDestinationItem({
    required this.label,
    required this.icon,
    required this.selectedIcon,
    required this.title,
  });

  final String label;
  final IconData icon;
  final IconData selectedIcon;
  final String title;
}

class AppShell extends StatelessWidget {
  const AppShell({
    super.key,
    required this.selectedIndex,
    required this.destinations,
    required this.onSelect,
    required this.settings,
    required this.onOpenSettings,
    required this.child,
  });

  final int selectedIndex;
  final List<NavDestinationItem> destinations;
  final ValueChanged<int> onSelect;
  final AppSettingsController settings;
  final VoidCallback onOpenSettings;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final width = MediaQuery.sizeOf(context).width;
    final isDesktop = width >= 960;
    final current = destinations[selectedIndex];

    return Scaffold(
      drawer: isDesktop
          ? null
          : Drawer(
              shape: const RoundedRectangleBorder(),
              child: _SideNavigation(
                selectedIndex: selectedIndex,
                destinations: destinations,
                onSelect: (index) {
                  Navigator.of(context).pop();
                  onSelect(index);
                },
              ),
            ),
      body: Row(
        children: [
          if (isDesktop)
            SizedBox(
              width: 248,
              child: _SideNavigation(
                selectedIndex: selectedIndex,
                destinations: destinations,
                onSelect: onSelect,
              ),
            ),
          Expanded(
            child: Column(
              children: [
                _TopHeader(
                  title: current.title,
                  showMenuButton: !isDesktop,
                  settings: settings,
                  onOpenSettings: onOpenSettings,
                ),
                Expanded(child: child),
                const _AppFooter(),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _SideNavigation extends StatelessWidget {
  const _SideNavigation({
    required this.selectedIndex,
    required this.destinations,
    required this.onSelect,
  });

  final int selectedIndex;
  final List<NavDestinationItem> destinations;
  final ValueChanged<int> onSelect;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      decoration: BoxDecoration(
        color: scheme.surface,
        border: Border(right: BorderSide(color: scheme.outlineVariant)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Container(
            height: 64,
            padding: const EdgeInsets.symmetric(horizontal: 18),
            decoration: BoxDecoration(
              border: Border(bottom: BorderSide(color: scheme.outlineVariant)),
            ),
            child: Row(
              children: [
                Container(
                  width: 40,
                  height: 40,
                  padding: const EdgeInsets.all(3),
                  decoration: BoxDecoration(
                    color: scheme.surfaceContainerHighest,
                    borderRadius: BorderRadius.circular(10),
                    border: Border.all(
                      color: AppBrand.oceanCyan.withValues(alpha: 0.35),
                    ),
                  ),
                  child: Image.asset(
                    AppBrand.logoIconAsset,
                    fit: BoxFit.contain,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      ShaderMask(
                        shaderCallback: (bounds) =>
                            AppBrand.brandGradientVivid.createShader(bounds),
                        child: Text(
                          'RSS Notification',
                          style: Theme.of(context).textTheme.titleSmall
                              ?.copyWith(
                                fontWeight: FontWeight.w800,
                                color: Colors.white,
                              ),
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                      Text(
                        'Multi-Channel Engine',
                        style: Theme.of(context).textTheme.labelSmall?.copyWith(
                          color: scheme.onSurface.withValues(alpha: 0.65),
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),
          Expanded(
            child: ListView.separated(
              padding: const EdgeInsets.symmetric(horizontal: 12),
              itemCount: destinations.length,
              separatorBuilder: (_, _) => const SizedBox(height: 4),
              itemBuilder: (context, index) {
                final item = destinations[index];
                final active = index == selectedIndex;
                return InkWell(
                  borderRadius: BorderRadius.circular(10),
                  onTap: () => onSelect(index),
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 14,
                      vertical: 12,
                    ),
                    decoration: BoxDecoration(
                      color: active
                          ? scheme.primary.withValues(alpha: 0.14)
                          : Colors.transparent,
                      borderRadius: BorderRadius.circular(10),
                      border: active
                          ? Border.all(
                              color: scheme.primary.withValues(alpha: 0.35),
                            )
                          : null,
                    ),
                    child: Row(
                      children: [
                        Icon(
                          active ? item.selectedIcon : item.icon,
                          size: 20,
                          color: active
                              ? scheme.primary
                              : scheme.onSurface.withValues(alpha: 0.72),
                        ),
                        const SizedBox(width: 12),
                        Text(
                          item.label,
                          style: Theme.of(context).textTheme.bodyMedium
                              ?.copyWith(
                                fontWeight: active
                                    ? FontWeight.w700
                                    : FontWeight.w500,
                                color: active
                                    ? scheme.primary
                                    : scheme.onSurface.withValues(alpha: 0.85),
                              ),
                        ),
                      ],
                    ),
                  ),
                );
              },
            ),
          ),
          Padding(
            padding: const EdgeInsets.all(16),
            child: Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: scheme.surfaceContainerHighest,
                borderRadius: BorderRadius.circular(10),
                border: Border.all(color: scheme.outlineVariant),
              ),
              child: Row(
                children: [
                  Icon(
                    Icons.lock_outline_rounded,
                    size: 16,
                    color: scheme.secondary,
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: Text(
                      AppStrings.of(context).encryptionNote,
                      style: Theme.of(context).textTheme.labelSmall?.copyWith(
                        color: scheme.onSurface.withValues(alpha: 0.75),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _TopHeader extends StatelessWidget {
  const _TopHeader({
    required this.title,
    required this.showMenuButton,
    required this.settings,
    required this.onOpenSettings,
  });

  final String title;
  final bool showMenuButton;
  final AppSettingsController settings;
  final VoidCallback onOpenSettings;

  @override
  Widget build(BuildContext context) {
    final s = AppStrings.of(context);
    final scheme = Theme.of(context).colorScheme;
    final compactHeader = MediaQuery.sizeOf(context).width < 680;
    final swaggerUrl = AppConfig.resolveSwaggerUrl(settings.apiBaseUrl);
    final online = settings.apiOnline;
    final statusColor = online == null
        ? scheme.outline
        : online
        ? const Color(0xFF34D399)
        : scheme.error;
    final statusLabel = online == null
        ? s.apiChecking
        : online
        ? s.apiOnline
        : s.apiOffline;

    return Container(
      height: 64,
      padding: const EdgeInsets.symmetric(horizontal: 20),
      decoration: BoxDecoration(
        color: scheme.surface,
        border: Border(bottom: BorderSide(color: scheme.outlineVariant)),
      ),
      child: Row(
        children: [
          if (showMenuButton)
            Builder(
              builder: (ctx) => IconButton(
                tooltip: 'Menu',
                icon: const Icon(Icons.menu),
                onPressed: () => Scaffold.of(ctx).openDrawer(),
              ),
            ),
          Expanded(
            child: Text(
              title,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: Theme.of(context).textTheme.titleMedium
                  ?.copyWith(fontWeight: FontWeight.w700),
            ),
          ),
          const SizedBox(width: 12),
          if (AppConfig.showApiStatusBadge) ...[
            Tooltip(
              message: statusLabel,
              child: InkWell(
                borderRadius: BorderRadius.circular(20),
                onTap: AppConfig.allowConnectionOverride
                    ? onOpenSettings
                    : null,
                child: Container(
                  padding: EdgeInsets.symmetric(
                    horizontal: compactHeader ? 8 : 12,
                    vertical: 6,
                  ),
                  decoration: BoxDecoration(
                    color: statusColor.withValues(alpha: 0.12),
                    borderRadius: BorderRadius.circular(20),
                    border: Border.all(
                      color: statusColor.withValues(alpha: 0.4),
                    ),
                  ),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Container(
                        width: 8,
                        height: 8,
                        decoration: BoxDecoration(
                          color: statusColor,
                          shape: BoxShape.circle,
                        ),
                      ),
                      if (!compactHeader) ...[
                        const SizedBox(width: 8),
                        Text(
                          statusLabel,
                          style: TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w600,
                            color: statusColor,
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              ),
            ),
            const SizedBox(width: 8),
          ],
          _LangTogglePill(settings: settings),
          const SizedBox(width: 6),
          IconButton(
            tooltip: settings.isDarkMode ? s.themeToLight : s.themeToDark,
            icon: Icon(
              settings.isDarkMode
                  ? Icons.light_mode_outlined
                  : Icons.dark_mode_outlined,
            ),
            onPressed: settings.toggleTheme,
          ),
          if (AppConfig.showSwaggerLink) ...[
            const SizedBox(width: 8),
            if (compactHeader)
              IconButton(
                tooltip: s.swaggerTooltipCompact(swaggerUrl),
                icon: const Icon(Icons.api_rounded),
                onPressed: () => openExternalUrl(swaggerUrl),
              )
            else
              Tooltip(
                message: s.swaggerTooltipFull(swaggerUrl),
                child: OutlinedButton.icon(
                  onPressed: () => openExternalUrl(swaggerUrl),
                  style: OutlinedButton.styleFrom(
                    visualDensity: VisualDensity.compact,
                    padding: const EdgeInsets.symmetric(
                      horizontal: 12,
                      vertical: 8,
                    ),
                  ),
                  icon: const Icon(Icons.open_in_new_rounded, size: 15),
                  label: const Text('Swagger API'),
                ),
              ),
          ],
          if (AppConfig.allowConnectionOverride) ...[
            const SizedBox(width: 4),
            IconButton(
              tooltip: s.settingsTooltip,
              icon: const Icon(Icons.settings_outlined),
              onPressed: onOpenSettings,
            ),
          ],
        ],
      ),
    );
  }
}

class _AppFooter extends StatelessWidget {
  const _AppFooter();

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final muted = scheme.onSurface.withValues(alpha: 0.65);

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 10),
      decoration: BoxDecoration(
        color: scheme.surface,
        border: Border(top: BorderSide(color: scheme.outlineVariant)),
      ),
      child: Wrap(
        alignment: WrapAlignment.spaceBetween,
        crossAxisAlignment: WrapCrossAlignment.center,
        spacing: 16,
        runSpacing: 6,
        children: [
          Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Image.asset(
                AppBrand.logoIconAsset,
                width: 18,
                height: 18,
                fit: BoxFit.contain,
              ),
              const SizedBox(width: 8),
              Flexible(
                child: Text(
                  AppStrings.of(context).footerCopy,
                  style: Theme.of(context).textTheme.labelSmall
                      ?.copyWith(color: muted),
                ),
              ),
            ],
          ),
          Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (AppConfig.showEnvBadge) ...[
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 8,
                    vertical: 3,
                  ),
                  decoration: BoxDecoration(
                    color: scheme.surfaceContainerHighest,
                    borderRadius: BorderRadius.circular(6),
                    border: Border.all(color: scheme.outlineVariant),
                  ),
                  child: Text(
                    AppConfig.environment.badgeLabel,
                    style: Theme.of(context).textTheme.labelSmall?.copyWith(
                      color: scheme.primary,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
                const SizedBox(width: 8),
              ],
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 3),
                decoration: BoxDecoration(
                  gradient: AppBrand.brandGradient,
                  borderRadius: BorderRadius.circular(6),
                ),
                child: Text(
                  'v${AppConfig.appVersion}',
                  style: Theme.of(context).textTheme.labelSmall?.copyWith(
                    color: Colors.white,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _LangTogglePill extends StatelessWidget {
  const _LangTogglePill({required this.settings});

  final AppSettingsController settings;

  @override
  Widget build(BuildContext context) {
    final s = AppStrings.of(context);
    final scheme = Theme.of(context).colorScheme;
    final isPt = settings.lang == AppLang.pt;
    final activeStyle = TextStyle(
      fontSize: 11.5,
      fontWeight: FontWeight.w800,
      letterSpacing: 0.4,
      color: scheme.primary,
    );
    final inactiveStyle = TextStyle(
      fontSize: 11.5,
      fontWeight: FontWeight.w600,
      letterSpacing: 0.4,
      color: scheme.onSurface.withValues(alpha: 0.48),
    );

    return Semantics(
      button: true,
      label: s.langToggleSemantics,
      child: Tooltip(
        message: s.langToggleTooltip,
        child: InkWell(
          key: const Key('lang-toggle-button'),
          borderRadius: BorderRadius.circular(20),
          onTap: settings.toggleLang,
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHighest,
              borderRadius: BorderRadius.circular(20),
              border: Border.all(color: scheme.outlineVariant),
            ),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text('PT', style: isPt ? activeStyle : inactiveStyle),
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 4),
                  child: Text(
                    '|',
                    style: TextStyle(
                      fontSize: 11,
                      color: scheme.onSurface.withValues(alpha: 0.35),
                    ),
                  ),
                ),
                Text('EN', style: !isPt ? activeStyle : inactiveStyle),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
