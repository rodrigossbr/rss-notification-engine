package br.com.rss.notificationengine.core.validation;

import br.com.rss.notificationengine.adapters.out.template.FreeMarkerTemplateEngineAdapter;
import br.com.rss.notificationengine.core.domain.NotificationAttachment;
import br.com.rss.notificationengine.core.domain.NotificationContent;
import br.com.rss.notificationengine.core.domain.NotificationTemplateRef;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.SendNotificationCommand;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.TemplateProcessingException;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidatorsTest {

    private final SendNotificationValidator sendValidator = new SendNotificationValidator();
    private final TemplateValidator templateValidator = new TemplateValidator(new FreeMarkerTemplateEngineAdapter());
    private final ProviderConfigValidator providerValidator = new ProviderConfigValidator();

    @Test
    void shouldValidateSendNotificationCommands() {
        SendNotificationCommand validEmail = SendNotificationCommand.builder()
                .channel(NotificationChannel.EMAIL)
                .destination("user@example.com")
                .content(NotificationContent.builder()
                        .body("Olá")
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("doc.txt")
                                .contentType("text/plain")
                                .contentBase64(Base64.getEncoder().encodeToString("abc".getBytes()))
                                .build()))
                        .build())
                .maxAttempts(3)
                .build();
        assertThatCode(() -> sendValidator.validate(validEmail)).doesNotThrowAnyException();

        SendNotificationCommand validSms = SendNotificationCommand.builder()
                .channel(NotificationChannel.SMS)
                .destination("+5551999999999")
                .template(NotificationTemplateRef.builder().templateKey("otp").build())
                .build();
        assertThatCode(() -> sendValidator.validate(validSms)).doesNotThrowAnyException();

        SendNotificationCommand validPush = SendNotificationCommand.builder()
                .channel(NotificationChannel.PUSH)
                .destination("my-topic")
                .content(NotificationContent.builder().body("Alert").build())
                .build();
        assertThatCode(() -> sendValidator.validate(validPush)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectInvalidSendNotificationCommands() {
        assertThatThrownBy(() -> sendValidator.validate(null)).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder().build()))
                .isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.EMAIL)
                .destination("not-an-email")
                .content(NotificationContent.builder().body("x").build())
                .build())).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.WHATSAPP)
                .destination("123")
                .content(NotificationContent.builder().body("x").build())
                .build())).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.PUSH)
                .destination("a")
                .content(NotificationContent.builder().body("x").build())
                .build())).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.EMAIL)
                .destination("a@b.com")
                .build())).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.SMS)
                .destination("+5551999999999")
                .content(NotificationContent.builder()
                        .body("hi")
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("a.txt").contentBase64("YWJj").build()))
                        .build())
                .build())).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.EMAIL)
                .destination("a@b.com")
                .content(NotificationContent.builder()
                        .body("hi")
                        .attachments(List.of(NotificationAttachment.builder()
                                .filename("a.txt").contentBase64("not-valid-base64!!!").build()))
                        .build())
                .build())).isInstanceOf(BusinessException.class);

        assertThatThrownBy(() -> sendValidator.validate(SendNotificationCommand.builder()
                .channel(NotificationChannel.EMAIL)
                .destination("a@b.com")
                .content(NotificationContent.builder().body("hi").build())
                .maxAttempts(11)
                .build())).isInstanceOf(BusinessException.class);
    }

    @Test
    void shouldValidateTemplates() {
        Template valid = Template.builder()
                .templateKey("welcome-email")
                .name("Welcome")
                .channel(NotificationChannel.EMAIL)
                .subjectTemplate("Hi ${name}")
                .bodyTemplate("<p>Hello ${name}</p>")
                .build();
        assertThatCode(() -> templateValidator.validate(valid)).doesNotThrowAnyException();

        assertThatThrownBy(() -> templateValidator.validate(null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> templateValidator.validate(valid.toBuilder().templateKey("a").build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> templateValidator.validate(valid.toBuilder().name(" ").build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> templateValidator.validate(valid.toBuilder().channel(null).build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> templateValidator.validate(valid.toBuilder().bodyTemplate(" ").build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> templateValidator.validate(valid.toBuilder().bodyTemplate("${broken").build()))
                .isInstanceOf(TemplateProcessingException.class);
    }

    @Test
    void shouldValidateProviderConfigs() {
        ProviderConfig valid = ProviderConfig.builder()
                .code("resend-main")
                .name("Resend")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .enabled(true)
                .priority(10)
                .settings(Map.of("apiKey", "re_123", "from", "a@b.com"))
                .build();
        assertThatCode(() -> providerValidator.validate(valid)).doesNotThrowAnyException();

        ProviderConfig disabledMissingSettings = valid.toBuilder().enabled(false).settings(Map.of()).build();
        assertThatCode(() -> providerValidator.validate(disabledMissingSettings)).doesNotThrowAnyException();

        assertThatThrownBy(() -> providerValidator.validate(null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().code("!bad").build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().name("").build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().channel(null).build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().type(null).build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().channel(NotificationChannel.SMS).build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().priority(-1).build()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> providerValidator.validate(valid.toBuilder().settings(Map.of()).build()))
                .isInstanceOf(BusinessException.class);
    }
}
