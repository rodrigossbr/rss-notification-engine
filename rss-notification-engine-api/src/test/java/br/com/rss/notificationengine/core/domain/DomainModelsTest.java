package br.com.rss.notificationengine.core.domain;

import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DomainModelsTest {

    @Test
    void shouldExposeChannelAndProviderMetadata() {
        assertThat(NotificationChannel.EMAIL.getRoutingSegment()).isEqualTo("email");
        assertThat(NotificationChannel.EMAIL.isSubjectSupported()).isTrue();
        assertThat(NotificationChannel.EMAIL.isAttachmentsSupported()).isTrue();
        assertThat(NotificationChannel.SMS.isAttachmentsSupported()).isFalse();

        assertThat(ProviderType.SMTP.supports(NotificationChannel.EMAIL)).isTrue();
        assertThat(ProviderType.SMTP.supports(NotificationChannel.SMS)).isFalse();
        assertThat(ProviderType.MOCK.supports(NotificationChannel.WHATSAPP)).isTrue();
        assertThat(ProviderType.WEBHOOK.supports(NotificationChannel.PUSH)).isTrue();
        assertThat(ProviderType.NTFY.isSelfHostedCapable()).isTrue();
    }

    @Test
    void shouldHandleNullCollectionsSafely() {
        NotificationContent content = NotificationContent.builder().body("oi").build();
        assertThat(content.safeAttachments()).isEmpty();
        assertThat(content.safeMetadata()).isEmpty();

        NotificationTemplateRef ref = NotificationTemplateRef.builder().templateKey("k").build();
        assertThat(ref.safeParams()).isEmpty();

        NotificationLog log = NotificationLog.builder().status(NotificationStatus.PENDING).build();
        assertThat(log.safeAttempts()).isEmpty();
    }

    @Test
    void shouldParseProviderConfigSettingsSafely() {
        ProviderConfig empty = ProviderConfig.builder().code("p1").build();
        assertThat(empty.setting("host")).isNull();
        assertThat(empty.settingOrDefault("host", "localhost")).isEqualTo("localhost");
        assertThat(empty.settingAsBoolean("ssl", true)).isTrue();
        assertThat(empty.settingAsInt("port", 587)).isEqualTo(587);

        ProviderConfig config = ProviderConfig.builder()
                .code("p2")
                .settings(Map.of(
                        "host", "smtp.local",
                        "blank", "   ",
                        "ssl", "true",
                        "port", "2525",
                        "badPort", "abc"
                ))
                .build();

        assertThat(config.settingOrDefault("host", "x")).isEqualTo("smtp.local");
        assertThat(config.settingOrDefault("blank", "fallback")).isEqualTo("fallback");
        assertThat(config.settingAsBoolean("ssl", false)).isTrue();
        assertThat(config.settingAsBoolean("blank", true)).isTrue();
        assertThat(config.settingAsInt("port", 587)).isEqualTo(2525);
        assertThat(config.settingAsInt("badPort", 587)).isEqualTo(587);
        assertThat(config.settingAsInt("blank", 587)).isEqualTo(587);
    }

    @Test
    void shouldConvertDefaultPropertiesAndCalculateBackoff() {
        NotificationProperties props = new NotificationProperties();
        props.getRetry().setInitialDelayMs(1000L);
        props.getRetry().setMultiplier(3.0);
        props.getRetry().setMaxDelayMs(5000L);

        assertThat(props.getRetry().calculateDelayMs(1)).isEqualTo(1000L);
        assertThat(props.getRetry().calculateDelayMs(2)).isEqualTo(3000L);
        assertThat(props.getRetry().calculateDelayMs(3)).isEqualTo(5000L);

        NotificationProperties.DefaultProviderProperties p = new NotificationProperties.DefaultProviderProperties();
        p.setCode(" SMTP-Local ");
        p.setName("SMTP");
        p.setChannel(NotificationChannel.EMAIL);
        p.setType(ProviderType.SMTP);
        p.setSettings(Map.of("host", "localhost"));
        props.setProviders(List.of(p));

        List<ProviderConfig> configs = props.toDefaultProviderConfigs();
        assertThat(configs).hasSize(1);
        assertThat(configs.getFirst().getCode()).isEqualTo("smtp-local");
        assertThat(configs.getFirst().getSource()).isEqualTo("PROPERTIES");
    }
}
