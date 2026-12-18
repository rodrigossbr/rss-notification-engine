package br.com.rss.notificationengine.core.domain.enums;

public enum NotificationStatus {
    PENDING,
    QUEUED,
    PROCESSING,
    RETRYING,
    SENT,
    FAILED,
    DLQ
}
