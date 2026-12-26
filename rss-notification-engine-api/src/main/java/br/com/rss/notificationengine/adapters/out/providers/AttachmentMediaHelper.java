package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationAttachment;

import java.util.Base64;
import java.util.Locale;
import java.util.Map;

final class AttachmentMediaHelper {

    private static final Map<String, String> EXTENSION_MIME_TYPES = Map.ofEntries(
            Map.entry("pdf", "application/pdf"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("webp", "image/webp"),
            Map.entry("gif", "image/gif"),
            Map.entry("mp4", "video/mp4"),
            Map.entry("3gp", "video/3gpp"),
            Map.entry("mp3", "audio/mpeg"),
            Map.entry("ogg", "audio/ogg"),
            Map.entry("opus", "audio/ogg"),
            Map.entry("aac", "audio/aac"),
            Map.entry("m4a", "audio/mp4"),
            Map.entry("txt", "text/plain"),
            Map.entry("csv", "text/csv"),
            Map.entry("json", "application/json"),
            Map.entry("xml", "application/xml"),
            Map.entry("zip", "application/zip"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation")
    );

    private AttachmentMediaHelper() {
    }

    static String resolveContentType(NotificationAttachment attachment) {
        if (attachment.contentType() != null && !attachment.contentType().isBlank()) {
            return attachment.contentType().trim().toLowerCase(Locale.ROOT);
        }
        String filename = attachment.filename();
        if (filename != null) {
            int dot = filename.lastIndexOf('.');
            if (dot >= 0 && dot < filename.length() - 1) {
                String ext = filename.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
                String inferred = EXTENSION_MIME_TYPES.get(ext);
                if (inferred != null) {
                    return inferred;
                }
            }
        }
        return "application/octet-stream";
    }

    static String classifyMediaType(String contentType) {
        String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("image/")) {
            return "image";
        }
        if (normalized.startsWith("video/")) {
            return "video";
        }
        if (normalized.startsWith("audio/")) {
            return "audio";
        }
        return "document";
    }

    static byte[] decodeBytes(NotificationAttachment attachment) {
        return Base64.getDecoder().decode(attachment.contentBase64());
    }

    static String sanitizeHeaderValue(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }
}
