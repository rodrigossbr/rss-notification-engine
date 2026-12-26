import '../models/notification_models.dart';
import 'file_picker_stub.dart'
    if (dart.library.js_interop) 'file_picker_web.dart'
    as impl;

Future<List<NotificationAttachmentPayload>> pickAttachmentFiles({
  String accept = '',
}) {
  return impl.pickAttachmentFilesImpl(accept: accept);
}

String formatFileSize(int bytes) {
  if (bytes < 1024) return '$bytes B';
  if (bytes < 1024 * 1024) {
    return '${(bytes / 1024).toStringAsFixed(1)} KB';
  }
  return '${(bytes / (1024 * 1024)).toStringAsFixed(2)} MB';
}

String inferMimeType(String filename, String? browserType) {
  if (browserType != null && browserType.trim().isNotEmpty) {
    return browserType.trim().toLowerCase();
  }
  final dot = filename.lastIndexOf('.');
  if (dot < 0 || dot >= filename.length - 1) {
    return 'application/octet-stream';
  }
  return switch (filename.substring(dot + 1).toLowerCase()) {
    'pdf' => 'application/pdf',
    'png' => 'image/png',
    'jpg' || 'jpeg' => 'image/jpeg',
    'webp' => 'image/webp',
    'gif' => 'image/gif',
    'mp4' => 'video/mp4',
    'mp3' => 'audio/mpeg',
    'ogg' || 'opus' => 'audio/ogg',
    'txt' => 'text/plain',
    'csv' => 'text/csv',
    'json' => 'application/json',
    'xml' => 'application/xml',
    'zip' => 'application/zip',
    'doc' => 'application/msword',
    'docx' =>
      'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    'xls' => 'application/vnd.ms-excel',
    'xlsx' =>
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    _ => 'application/octet-stream',
  };
}
