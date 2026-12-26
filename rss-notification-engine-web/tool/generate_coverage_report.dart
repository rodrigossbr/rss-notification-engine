import 'dart:convert';
import 'dart:io';

/// Pure-Dart LCOV -> HTML coverage report generator (cross-platform, zero deps).
///
/// Usage:
///   flutter test --coverage --dart-define-from-file=config/env.test.json
///   dart run tool/generate_coverage_report.dart [--open] [--min-coverage=80]
void main(List<String> args) {
  final shouldOpen = args.contains('--open');
  double? minCoverage;
  for (final arg in args) {
    if (arg.startsWith('--min-coverage=')) {
      minCoverage = double.tryParse(arg.substring('--min-coverage='.length));
    }
  }

  final lcovFile = File('coverage/lcov.info');
  if (!lcovFile.existsSync()) {
    stderr.writeln(
      'Arquivo coverage/lcov.info não encontrado. Execute antes: '
      'flutter test --coverage --dart-define-from-file=config/env.test.json',
    );
    exit(1);
  }

  final records = _parseLcov(lcovFile.readAsLinesSync());
  final totalLines = records.fold<int>(0, (s, r) => s + r.linesFound);
  final hitLines = records.fold<int>(0, (s, r) => s + r.linesHit);
  final totalPct = totalLines == 0 ? 100.0 : (hitLines / totalLines) * 100.0;

  final htmlDir = Directory('coverage/html')..createSync(recursive: true);
  final filesDir = Directory('coverage/html/files')..createSync(recursive: true);

  for (var i = 0; i < records.length; i++) {
    final rec = records[i];
    final pageName = 'file_$i.html';
    File('${filesDir.path}/$pageName').writeAsStringSync(
      _buildFileHtml(rec),
      encoding: utf8,
    );
  }

  final indexFile = File('${htmlDir.path}/index.html');
  indexFile.writeAsStringSync(
    _buildIndexHtml(records, hitLines, totalLines, totalPct),
    encoding: utf8,
  );

  stdout.writeln(
    'Relatório HTML de cobertura gerado em: ${indexFile.absolute.path}',
  );
  stdout.writeln(
    'Cobertura total de linhas: ${totalPct.toStringAsFixed(1)}% '
    '($hitLines/$totalLines linhas em ${records.length} arquivo(s))',
  );

  if (shouldOpen) {
    _openInBrowser(indexFile.absolute.path);
  }

  if (minCoverage != null && totalPct < minCoverage) {
    stderr.writeln(
      'Cobertura ${totalPct.toStringAsFixed(1)}% abaixo do mínimo exigido '
      '(${minCoverage.toStringAsFixed(1)}%).',
    );
    exit(2);
  }
}

class _FileCoverage {
  _FileCoverage(this.sourcePath);

  final String sourcePath;
  final Map<int, int> lineHits = {};
  int linesFound = 0;
  int linesHit = 0;

  double get percent => linesFound == 0 ? 100.0 : (linesHit / linesFound) * 100;
}

List<_FileCoverage> _parseLcov(List<String> lines) {
  final result = <_FileCoverage>[];
  _FileCoverage? current;

  for (final raw in lines) {
    final line = raw.trim();
    if (line.startsWith('SF:')) {
      current = _FileCoverage(line.substring(3).replaceAll('\\', '/'));
    } else if (line.startsWith('DA:') && current != null) {
      final parts = line.substring(3).split(',');
      if (parts.length >= 2) {
        final lineNo = int.tryParse(parts[0]);
        final hits = int.tryParse(parts[1]);
        if (lineNo != null && hits != null) {
          current.lineHits[lineNo] = hits;
        }
      }
    } else if (line.startsWith('LF:') && current != null) {
      current.linesFound = int.tryParse(line.substring(3)) ?? 0;
    } else if (line.startsWith('LH:') && current != null) {
      current.linesHit = int.tryParse(line.substring(3)) ?? 0;
    } else if (line == 'end_of_record' && current != null) {
      if (current.linesFound == 0 && current.lineHits.isNotEmpty) {
        current.linesFound = current.lineHits.length;
        current.linesHit = current.lineHits.values.where((h) => h > 0).length;
      }
      result.add(current);
      current = null;
    }
  }

  result.sort((a, b) => a.percent.compareTo(b.percent));
  return result;
}

String _colorClass(double pct) {
  if (pct >= 90) return 'high';
  if (pct >= 75) return 'med';
  return 'low';
}

String _esc(String input) => const HtmlEscape().convert(input);

String _buildIndexHtml(
  List<_FileCoverage> records,
  int hit,
  int total,
  double pct,
) {
  final rows = StringBuffer();
  for (var i = 0; i < records.length; i++) {
    final rec = records[i];
    final cls = _colorClass(rec.percent);
    rows.writeln('''
      <tr>
        <td><a href="files/file_$i.html">${_esc(rec.sourcePath)}</a></td>
        <td>
          <div class="bar"><div class="fill $cls" style="width:${rec.percent.toStringAsFixed(1)}%"></div></div>
        </td>
        <td class="num $cls">${rec.percent.toStringAsFixed(1)}%</td>
        <td class="num">${rec.linesHit} / ${rec.linesFound}</td>
      </tr>
    ''');
  }

  final now = DateTime.now().toIso8601String();
  final totalCls = _colorClass(pct);
  return '''<!DOCTYPE html>
<html lang="pt-BR">
<head>
  <meta charset="UTF-8" />
  <title>RSS Notification Engine Web — Relatório de Cobertura</title>
  <style>
    body { font-family: system-ui, -apple-system, sans-serif; background:#090f1d; color:#e2e8f0; margin:0; padding:24px; }
    .wrap { max-width:1100px; margin:0 auto; }
    h1 { margin:0 0 6px; font-size:22px; }
    .sub { color:#94a3b8; font-size:13px; margin-bottom:20px; }
    .cards { display:flex; gap:14px; flex-wrap:wrap; margin-bottom:22px; }
    .card { background:#0f172a; border:1px solid #23334f; border-radius:12px; padding:16px 20px; min-width:180px; }
    .card .label { font-size:12px; color:#94a3b8; }
    .card .val { font-size:26px; font-weight:800; margin-top:4px; }
    table { width:100%; border-collapse:collapse; background:#0f172a; border:1px solid #23334f; border-radius:12px; overflow:hidden; }
    th, td { padding:10px 14px; border-bottom:1px solid #1e293b; text-align:left; font-size:13px; }
    th { background:#162238; color:#cbd5e1; font-weight:700; }
    a { color:#38bdf8; text-decoration:none; }
    a:hover { text-decoration:underline; }
    .num { text-align:right; font-variant-numeric:tabular-nums; white-space:nowrap; }
    .bar { width:160px; height:8px; background:#1e293b; border-radius:999px; overflow:hidden; }
    .fill { height:100%; }
    .high { color:#34d399; } .fill.high { background:#10b981; }
    .med { color:#fbbf24; } .fill.med { background:#f59e0b; }
    .low { color:#f87171; } .fill.low { background:#ef4444; }
  </style>
</head>
<body>
  <div class="wrap">
    <h1>RSS Notification Engine Web — Cobertura de Testes (LCOV)</h1>
    <div class="sub">Gerado em ${_esc(now)}</div>
    <div class="cards">
      <div class="card"><div class="label">Cobertura Total</div><div class="val $totalCls">${pct.toStringAsFixed(1)}%</div></div>
      <div class="card"><div class="label">Linhas Cobertas</div><div class="val">$hit / $total</div></div>
      <div class="card"><div class="label">Arquivos Analisados</div><div class="val">${records.length}</div></div>
    </div>
    <table>
      <thead>
        <tr><th>Arquivo</th><th>Progresso</th><th class="num">%</th><th class="num">Linhas</th></tr>
      </thead>
      <tbody>
        $rows
      </tbody>
    </table>
  </div>
</body>
</html>''';
}

String _buildFileHtml(_FileCoverage rec) {
  final sourceFile = File(rec.sourcePath);
  final sourceLines = sourceFile.existsSync()
      ? sourceFile.readAsLinesSync()
      : const <String>[];

  final body = StringBuffer();
  for (var i = 0; i < sourceLines.length; i++) {
    final lineNo = i + 1;
    final hits = rec.lineHits[lineNo];
    final cls = hits == null ? '' : (hits > 0 ? 'hit' : 'miss');
    final hitText = hits == null ? '' : '$hits';
    body.writeln(
      '<tr class="$cls"><td class="ln">$lineNo</td><td class="hits">$hitText</td>'
      '<td class="code"><pre>${_esc(sourceLines[i])}</pre></td></tr>',
    );
  }

  return '''<!DOCTYPE html>
<html lang="pt-BR">
<head>
  <meta charset="UTF-8" />
  <title>${_esc(rec.sourcePath)} — Cobertura</title>
  <style>
    body { font-family: system-ui, -apple-system, sans-serif; background:#090f1d; color:#e2e8f0; margin:0; padding:20px; }
    a { color:#38bdf8; text-decoration:none; }
    h2 { margin:8px 0 4px; font-size:18px; }
    .meta { color:#94a3b8; font-size:13px; margin-bottom:16px; }
    table { width:100%; border-collapse:collapse; font-family: ui-monospace, Consolas, monospace; font-size:12px; }
    td { padding:2px 8px; vertical-align:top; }
    .ln, .hits { width:48px; text-align:right; color:#64748b; user-select:none; border-right:1px solid #1e293b; }
    pre { margin:0; white-space:pre-wrap; word-break:break-word; }
    tr.hit { background:rgba(16,185,129,0.14); }
    tr.miss { background:rgba(239,68,68,0.22); }
  </style>
</head>
<body>
  <a href="../index.html">← Voltar ao resumo</a>
  <h2>${_esc(rec.sourcePath)}</h2>
  <div class="meta">${rec.percent.toStringAsFixed(1)}% (${rec.linesHit}/${rec.linesFound} linhas)</div>
  <table>$body</table>
</body>
</html>''';
}

void _openInBrowser(String filePath) {
  try {
    if (Platform.isWindows) {
      Process.start('rundll32', ['url.dll,FileProtocolHandler', filePath]);
    } else if (Platform.isMacOS) {
      Process.start('open', [filePath]);
    } else if (Platform.isLinux) {
      Process.start('xdg-open', [filePath]);
    }
  } catch (_) {
    // Ignore browser launch errors in headless environments.
  }
}
