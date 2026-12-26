import 'package:material_ui/material_ui.dart';

import '../../core/models/enums.dart';
import '../../core/theme/app_theme.dart';

class StatusBadge extends StatelessWidget {
  const StatusBadge({super.key, required this.status});

  final NotificationStatus status;

  @override
  Widget build(BuildContext context) {
    final (bg, fg, icon) = switch (status) {
      NotificationStatus.sent => (
        const Color(0xFF10B981).withValues(alpha: 0.16),
        const Color(0xFF34D399),
        Icons.check_circle_outline,
      ),
      NotificationStatus.delivered => (
        const Color(0xFF059669).withValues(alpha: 0.18),
        const Color(0xFF10B981),
        Icons.done_all,
      ),
      NotificationStatus.read => (
        const Color(0xFF0284C7).withValues(alpha: 0.18),
        const Color(0xFF38BDF8),
        Icons.visibility_outlined,
      ),
      NotificationStatus.bounced => (
        const Color(0xFFF97316).withValues(alpha: 0.18),
        const Color(0xFFFB923C),
        Icons.assignment_return_outlined,
      ),
      NotificationStatus.queued || NotificationStatus.pending => (
        const Color(0xFF38BDF8).withValues(alpha: 0.16),
        const Color(0xFF38BDF8),
        Icons.schedule,
      ),
      NotificationStatus.processing => (
        const Color(0xFF818CF8).withValues(alpha: 0.18),
        const Color(0xFF818CF8),
        Icons.sync,
      ),
      NotificationStatus.retrying => (
        const Color(0xFFF59E0B).withValues(alpha: 0.18),
        const Color(0xFFFBBF24),
        Icons.refresh,
      ),
      NotificationStatus.failed || NotificationStatus.dlq => (
        const Color(0xFFEF4444).withValues(alpha: 0.18),
        const Color(0xFFF87171),
        Icons.error_outline,
      ),
    };

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: fg.withValues(alpha: 0.35)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 14, color: fg),
          const SizedBox(width: 5),
          Text(
            status.label,
            style: TextStyle(
              color: fg,
              fontSize: 12,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}

class ChannelBadge extends StatelessWidget {
  const ChannelBadge({super.key, required this.channel});

  final NotificationChannel channel;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final color = switch (channel) {
      NotificationChannel.email =>
        isDark ? AppBrand.brightBlue : AppBrand.cobaltBlue,
      NotificationChannel.push =>
        isDark ? AppBrand.brightCyan : AppBrand.oceanCyan,
      NotificationChannel.whatsapp => AppBrand.emerald,
      NotificationChannel.sms => isDark ? const Color(0xFF2DD4BF) : AppBrand.teal,
    };

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: color.withValues(alpha: 0.32)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(channel.icon, size: 14, color: color),
          const SizedBox(width: 6),
          Text(
            channel.label,
            style: TextStyle(
              color: color,
              fontSize: 12,
              fontWeight: FontWeight.w600,
            ),
          ),
        ],
      ),
    );
  }
}
