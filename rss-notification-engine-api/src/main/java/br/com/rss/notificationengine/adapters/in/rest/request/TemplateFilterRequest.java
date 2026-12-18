package br.com.rss.notificationengine.adapters.in.rest.request;

import br.com.rss.notificationengine.core.domain.TemplateSearchFilter;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TemplateFilterRequest {

    private String search;
    private NotificationChannel channel;
    private Boolean active;

    public TemplateSearchFilter toFilter() {
        return TemplateSearchFilter.builder()
                .search(search)
                .channel(channel)
                .active(active)
                .build();
    }
}
