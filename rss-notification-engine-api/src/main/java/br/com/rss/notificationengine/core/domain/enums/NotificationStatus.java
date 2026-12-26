package br.com.rss.notificationengine.core.domain.enums;

public enum NotificationStatus {
    PENDING,
    QUEUED,
    PROCESSING,
    RETRYING,
    SENT,
    DELIVERED,
    READ,
    BOUNCED,
    FAILED,
    DLQ
}
