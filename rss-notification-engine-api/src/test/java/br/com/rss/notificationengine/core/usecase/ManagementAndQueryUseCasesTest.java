package br.com.rss.notificationengine.core.usecase;

import br.com.rss.notificationengine.adapters.out.providers.MockNotificationProviderAdapter;
import br.com.rss.notificationengine.adapters.out.providers.ProviderStrategyRegistry;
import br.com.rss.notificationengine.adapters.out.template.FreeMarkerTemplateEngineAdapter;
import br.com.rss.notificationengine.config.NotificationProperties;
import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.NotificationSearchFilter;
import br.com.rss.notificationengine.core.domain.NotificationStats;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.Template;
import br.com.rss.notificationengine.core.domain.TemplatePreviewResult;
import br.com.rss.notificationengine.core.domain.TemplateSearchFilter;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.domain.enums.NotificationStatus;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.exception.DuplicateResourceException;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.exception.ResourceNotFoundException;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import br.com.rss.notificationengine.core.ports.out.NotificationLogRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.ProviderConfigRepositoryPort;
import br.com.rss.notificationengine.core.ports.out.TemplateRepositoryPort;
import br.com.rss.notificationengine.core.validation.ProviderConfigValidator;
import br.com.rss.notificationengine.core.validation.TemplateValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManagementAndQueryUseCasesTest {

    @Mock
    private NotificationLogRepositoryPort logRepositoryPort;
    @Mock
    private NotificationBrokerPort brokerPort;
    @Mock
    private TemplateRepositoryPort templateRepositoryPort;
    @Mock
    private ProviderConfigRepositoryPort providerRepositoryPort;

    private QueryNotificationLogUseCase queryUseCase;
    private ManageTemplateUseCase templateUseCase;
    private ManageProviderUseCase providerUseCase;

    @BeforeEach
    void setUp() {
        queryUseCase = new QueryNotificationLogUseCase(logRepositoryPort, brokerPort);

        FreeMarkerTemplateEngineAdapter engine = new FreeMarkerTemplateEngineAdapter();
        templateUseCase = new ManageTemplateUseCase(templateRepositoryPort, engine, new TemplateValidator(engine));

        NotificationProperties props = new NotificationProperties();
        NotificationProperties.DefaultProviderProperties defaultMock =
                new NotificationProperties.DefaultProviderProperties();
        defaultMock.setCode("email-mock");
        defaultMock.setName("Mock Email");
        defaultMock.setChannel(NotificationChannel.EMAIL);
        defaultMock.setType(ProviderType.MOCK);
        defaultMock.setPriority(50);
        defaultMock.setEnabled(true);
        props.setProviders(List.of(defaultMock));

        providerUseCase = new ManageProviderUseCase(
                providerRepositoryPort,
                props,
                new ProviderConfigValidator(),
                new ProviderStrategyRegistry(List.of(new MockNotificationProviderAdapter()))
        );
    }

    @Test
    void shouldQueryAndReplayNotifications() {
        UUID id = UUID.randomUUID();
        UUID sendId = UUID.randomUUID();
        NotificationLog dlq = NotificationLog.builder()
                .id(id).sendId(sendId).status(NotificationStatus.DLQ).attemptCount(3).build();

        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(dlq));
        when(logRepositoryPort.findBySendId(sendId)).thenReturn(List.of(dlq));
        when(logRepositoryPort.search(any(), any())).thenReturn(new PageImpl<>(List.of(dlq)));
        when(logRepositoryPort.getStats()).thenReturn(NotificationStats.builder().total(1).build());
        when(logRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(queryUseCase.findById(id).id()).isEqualTo(id);
        assertThat(queryUseCase.findBySendId(sendId)).hasSize(1);
        assertThat(queryUseCase.search(NotificationSearchFilter.builder().build(), PageRequest.of(0, 10)))
                .hasSize(1);
        assertThat(queryUseCase.getStats().total()).isEqualTo(1);

        NotificationLog replayed = queryUseCase.replay(id, "RESEND-1");
        assertThat(replayed.status()).isEqualTo(NotificationStatus.QUEUED);
        assertThat(replayed.requestedProvider()).isEqualTo("resend-1");
        assertThat(replayed.attemptCount()).isZero();
        verify(brokerPort).publish(replayed);

        NotificationLog sent = dlq.toBuilder().status(NotificationStatus.SENT).build();
        when(logRepositoryPort.findById(id)).thenReturn(Optional.of(sent));
        assertThatThrownBy(() -> queryUseCase.replay(id, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void shouldManageAndPreviewTemplates() {
        Template input = Template.builder()
                .templateKey("Welcome-Mail")
                .name("Welcome")
                .channel(NotificationChannel.EMAIL)
                .subjectTemplate("Oi ${name}")
                .bodyTemplate("Olá ${name}, plano ${plan}")
                .html(false)
                .active(true)
                .build();

        when(templateRepositoryPort.existsByTemplateKey("welcome-mail")).thenReturn(false);
        when(templateRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Template created = templateUseCase.create(input);
        assertThat(created.getTemplateKey()).isEqualTo("welcome-mail");
        assertThat(created.getVariables()).containsExactly("name", "plan");

        when(templateRepositoryPort.existsByTemplateKey("welcome-mail")).thenReturn(true);
        assertThatThrownBy(() -> templateUseCase.create(input)).isInstanceOf(DuplicateResourceException.class);

        when(templateRepositoryPort.findByTemplateKey("welcome-mail")).thenReturn(Optional.of(created));
        Template updated = templateUseCase.update("welcome-mail", input.toBuilder().name("Novo").build());
        assertThat(updated.getName()).isEqualTo("Novo");

        TemplatePreviewResult preview = templateUseCase.previewByKey(
                "welcome-mail",
                Map.of("name", "Rodrigo", "plan", "Pro")
        );
        assertThat(preview.renderedSubject()).isEqualTo("Oi Rodrigo");
        assertThat(preview.renderedBody()).isEqualTo("Olá Rodrigo, plano Pro");
        assertThat(preview.missingVariables()).isEmpty();

        assertThatThrownBy(() -> templateUseCase.previewInline(null, " ", false, Map.of()))
                .isInstanceOf(BusinessException.class);

        when(templateRepositoryPort.search(any(), any())).thenReturn(new PageImpl<>(List.of(created)));
        assertThat(templateUseCase.search(TemplateSearchFilter.builder().build(), PageRequest.of(0, 10)))
                .hasSize(1);

        templateUseCase.delete("welcome-mail");
        verify(templateRepositoryPort).deleteByTemplateKey("welcome-mail");

        when(templateRepositoryPort.existsByTemplateKey("missing")).thenReturn(false);
        assertThatThrownBy(() -> templateUseCase.delete("missing")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldManageProvidersWithHybridResolutionAndSecretMasking() {
        ProviderConfig dbResend = ProviderConfig.builder()
                .id(UUID.randomUUID())
                .code("resend-prod")
                .name("Resend")
                .channel(NotificationChannel.EMAIL)
                .type(ProviderType.RESEND)
                .enabled(true)
                .priority(10)
                .settings(Map.of("apiKey", "re_secret_987654", "from", "no-reply@rss.dev"))
                .source("DATABASE")
                .build();

        when(providerRepositoryPort.findAll()).thenReturn(List.of(dbResend));

        List<ProviderConfig> effective = providerUseCase.listEffective(NotificationChannel.EMAIL);
        assertThat(effective).extracting(ProviderConfig::getCode)
                .containsExactly("resend-prod", "email-mock");

        Map<String, String> masked = providerUseCase.maskSecrets(dbResend);
        assertThat(masked.get("apiKey")).isEqualTo("****7654");
        assertThat(masked.get("from")).isEqualTo("no-reply@rss.dev");

        when(providerRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ProviderConfig updatedPreservingSecret = providerUseCase.update("resend-prod", dbResend.toBuilder()
                .priority(5)
                .settings(Map.of("apiKey", "****7654", "from", "new@rss.dev"))
                .build());
        assertThat(updatedPreservingSecret.setting("apiKey")).isEqualTo("re_secret_987654");
        assertThat(updatedPreservingSecret.setting("from")).isEqualTo("new@rss.dev");

        ProviderConfig toggled = providerUseCase.toggleEnabled("email-mock", false);
        assertThat(toggled.isEnabled()).isFalse();

        NotificationDispatchResult testResult = providerUseCase.testProvider("email-mock", "a@b.com", null, null);
        assertThat(testResult.providerType()).isEqualTo(ProviderType.MOCK);

        assertThatThrownBy(() -> providerUseCase.resolveActiveChain(NotificationChannel.SMS, null))
                .isInstanceOf(ProviderDeliveryException.class);
        assertThatThrownBy(() -> providerUseCase.resolveActiveChain(NotificationChannel.EMAIL, "unknown"))
                .isInstanceOf(ProviderDeliveryException.class);

        when(providerRepositoryPort.existsByCode("resend-prod")).thenReturn(true);
        providerUseCase.delete("resend-prod");
        verify(providerRepositoryPort).deleteByCode("resend-prod");
    }
}
