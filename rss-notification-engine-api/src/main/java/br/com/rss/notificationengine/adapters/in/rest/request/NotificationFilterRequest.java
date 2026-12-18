package br.com.rss.notificationengine.adapters.in.rest.request;

import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
public class NotificationFilterRequest {

    private UUID sendId;
    private String destination;
    private NotificationChannel channel;
    private NotificationStatus status;
    private String providerCode;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private Instant from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private Instant to;

    public NotificationSearchFilter toFilter() {
        return NotificationSearchFilter.builder()
                .sendId(sendId)
                .destination(destination)
                .channel(channel)
                .status(status)
                .providerCode(providerCode)
                .from(from)
                .to(to)
                .build();
    }
}
