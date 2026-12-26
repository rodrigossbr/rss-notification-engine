package br.com.rss.notificationengine.adapters.in.rest.response;

import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import lombok.Builder;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Builder
public record ProviderCatalogResponse(
        List<ChannelInfo> channels,
        List<ProviderTypeInfo> providerTypes
) {
    public static ProviderCatalogResponse buildDefault() {
        List<ChannelInfo> channels = Arrays.stream(NotificationChannel.values())
                .map(c -> new ChannelInfo(
                        c,
                        c.getDisplayName(),
                        c.getDescription(),
                        c.isSubjectSupported(),
                        c.isAttachmentsSupported()
                ))
                .toList();

        List<ProviderTypeInfo> types = Arrays.stream(ProviderType.values())
                .map(t -> new ProviderTypeInfo(
                        t,
                        t.getDisplayName(),
                        t.getSupportedChannels(),
                        t.getFreeTierInfo(),
                        t.isSelfHostedCapable(),
                        t.isWebhookSupported(),
                        t.getRequiredSettings(),
                        t.getOptionalSettings(),
                        t.getSecretSettings()
                ))
                .toList();

        return new ProviderCatalogResponse(channels, types);
    }

    public record ChannelInfo(
            NotificationChannel channel,
            String displayName,
            String description,
            boolean subjectSupported,
            boolean attachmentsSupported
    ) {
    }

    public record ProviderTypeInfo(
            ProviderType type,
            String displayName,
            Set<NotificationChannel> supportedChannels,
            String freeTierInfo,
            boolean selfHostedCapable,
            boolean webhookSupported,
            List<String> requiredSettings,
            List<String> optionalSettings,
            List<String> secretSettings
    ) {
    }
}
