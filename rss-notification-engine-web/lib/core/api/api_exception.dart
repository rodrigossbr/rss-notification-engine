import 'dart:convert';

class ApiException implements Exception {
  const ApiException({
    required this.message,
    this.statusCode,
    this.title,
    this.fieldErrors = const {},
  });

  final String message;
  final int? statusCode;
  final String? title;
  final Map<String, String> fieldErrors;

  factory ApiException.fromResponse(int statusCode, String body) {
    try {
      final decoded = jsonDecode(body);
      if (decoded is Map<String, dynamic>) {
        final title = decoded['title']?.toString();
        final detail = decoded['detail']?.toString();
        final fieldErrors = <String, String>{};

        final rawErrors = decoded['errors'] ?? decoded['fieldErrors'];
        if (rawErrors is Map) {
          rawErrors.forEach((k, v) {
            fieldErrors[k.toString()] = v.toString();
          });
        }

        final messageParts = <String>[
          if (detail != null && detail.isNotEmpty)
            detail
          else if (title != null && title.isNotEmpty)
            title
          else
            'Erro HTTP $statusCode',
          if (fieldErrors.isNotEmpty)
            fieldErrors.entries.map((e) => '${e.key}: ${e.value}').join(' | '),
        ];

        return ApiException(
          message: messageParts.join(' — '),
          statusCode: statusCode,
          title: title,
          fieldErrors: fieldErrors,
        );
      }
    } catch (_) {
      // Fallback to raw body below.
    }

    final trimmed = body.trim();
    return ApiException(
      message: trimmed.isNotEmpty ? trimmed : 'Erro HTTP $statusCode',
      statusCode: statusCode,
    );
  }

  @override
  String toString() => message;
}
