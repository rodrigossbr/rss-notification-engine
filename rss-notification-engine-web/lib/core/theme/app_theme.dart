import 'package:material_ui/material_ui.dart';

class AppBrand {
  const AppBrand._();

  // Exact logo gradient stops (Royal Cobalt -> Ocean Cyan -> Emerald Teal)
  static const Color cobaltBlue = Color(0xFF1D4ED8);
  static const Color brightBlue = Color(0xFF3B82F6);
  static const Color oceanCyan = Color(0xFF0284C7);
  static const Color brightCyan = Color(0xFF0EA5E9);
  static const Color teal = Color(0xFF0D9488);
  static const Color emerald = Color(0xFF10B981);

  static const String logoIconAsset = 'assets/images/logo-icon.png';
  static const String logoFullAsset = 'assets/images/logo-full.png';

  static const LinearGradient brandGradient = LinearGradient(
    colors: [cobaltBlue, oceanCyan, emerald],
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
  );

  static const LinearGradient brandGradientVivid = LinearGradient(
    colors: [brightBlue, brightCyan, emerald],
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
  );
}

class AppTheme {
  const AppTheme._();

  static const Color _bgDark = Color(0xFF090F1D);
  static const Color _surfaceDark = Color(0xFF0F172A);
  static const Color _surfaceAltDark = Color(0xFF162238);
  static const Color _outlineDark = Color(0xFF23334F);

  static const Color _bgLight = Color(0xFFF3F6FB);
  static const Color _surfaceLight = Color(0xFFFFFFFF);
  static const Color _surfaceAltLight = Color(0xFFF8FAFC);
  static const Color _outlineLight = Color(0xFFCBD5E1);

  static ThemeData dark() {
    final scheme = ColorScheme.fromSeed(
      seedColor: AppBrand.brightCyan,
      brightness: Brightness.dark,
      primary: AppBrand.brightCyan,
      onPrimary: const Color(0xFF041322),
      secondary: AppBrand.emerald,
      tertiary: AppBrand.brightBlue,
      surface: _surfaceDark,
      onSurface: const Color(0xFFE2E8F0),
      surfaceContainerHighest: _surfaceAltDark,
      outlineVariant: _outlineDark,
    );

    return _baseTheme(
      scheme: scheme,
      scaffoldBg: _bgDark,
      cardColor: _surfaceDark,
      borderColor: _outlineDark,
      inputFill: _surfaceAltDark,
    );
  }

  static ThemeData light() {
    final scheme = ColorScheme.fromSeed(
      seedColor: AppBrand.cobaltBlue,
      brightness: Brightness.light,
      primary: AppBrand.cobaltBlue,
      onPrimary: Colors.white,
      secondary: AppBrand.teal,
      onSecondary: Colors.white,
      tertiary: AppBrand.oceanCyan,
      surface: _surfaceLight,
      onSurface: const Color(0xFF0F172A),
      surfaceContainerHighest: _surfaceAltLight,
      outlineVariant: _outlineLight,
    );

    return _baseTheme(
      scheme: scheme,
      scaffoldBg: _bgLight,
      cardColor: _surfaceLight,
      borderColor: _outlineLight,
      inputFill: _surfaceAltLight,
    );
  }

  static ThemeData _baseTheme({
    required ColorScheme scheme,
    required Color scaffoldBg,
    required Color cardColor,
    required Color borderColor,
    required Color inputFill,
  }) {
    return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor: scaffoldBg,
      cardTheme: CardThemeData(
        color: cardColor,
        elevation: 0,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
          side: BorderSide(color: borderColor),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: inputFill,
        isDense: true,
        contentPadding: const EdgeInsets.symmetric(
          horizontal: 14,
          vertical: 14,
        ),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(10),
          borderSide: BorderSide(color: borderColor),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(10),
          borderSide: BorderSide(color: borderColor),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(10),
          borderSide: BorderSide(color: scheme.primary, width: 1.6),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 14),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(10),
          ),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          side: BorderSide(color: borderColor),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(10),
          ),
        ),
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: cardColor,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: BorderSide(color: borderColor),
        ),
      ),
      dividerTheme: DividerThemeData(color: borderColor, thickness: 1),
      chipTheme: ChipThemeData(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
        side: BorderSide(color: borderColor),
      ),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
      ),
    );
  }
}
