import 'dart:async';
import 'dart:convert';
import 'dart:js_interop';

import 'package:web/web.dart' as web;

import '../models/notification_models.dart';
import 'file_picker_helper.dart';

Future<List<NotificationAttachmentPayload>> pickAttachmentFilesImpl({
  String accept = '',
}) async {
  final input = web.HTMLInputElement()
    ..type = 'file'
    ..multiple = true;
  if (accept.isNotEmpty) {
    input.accept = accept;
  }

  final completer = Completer<List<NotificationAttachmentPayload>>();

  void finish(List<NotificationAttachmentPayload> result) {
    if (!completer.isCompleted) {
      completer.complete(result);
    }
  }

  input.addEventListener(
    'change',
    ((web.Event _) async {
      final files = input.files;
      if (files == null || files.length == 0) {
        finish(const []);
        return;
      }

      final picked = <NotificationAttachmentPayload>[];
      for (var i = 0; i < files.length; i++) {
        final file = files.item(i);
        if (file == null) continue;
        final buffer = await file.arrayBuffer().toDart;
        final bytes = buffer.toDart.asUint8List();
        final mime = inferMimeType(file.name, file.type);
        picked.add(
          NotificationAttachmentPayload(
            filename: file.name,
            contentType: mime,
            contentBase64: base64Encode(bytes),
            sizeBytes: bytes.length,
          ),
        );
      }
      finish(picked);
    }).toJS,
  );

  input.addEventListener(
    'cancel',
    ((web.Event _) {
      finish(const []);
    }).toJS,
  );

  input.click();
  return completer.future;
}
