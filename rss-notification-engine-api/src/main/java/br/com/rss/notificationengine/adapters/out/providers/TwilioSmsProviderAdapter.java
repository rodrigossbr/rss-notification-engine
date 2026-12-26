package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.NotificationDispatchResult;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.ProviderDeliveryException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TwilioSmsProviderAdapter implements NotificationProviderStrategy {

    private final RestClient notificationRestClient;

    @Override
    public ProviderType getType() {
        return ProviderType.TWILIO;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NotificationDispatchResult send(NotificationLog notification, ProviderConfig config) {
        String baseUrl = config.settingOrDefault("baseUrl", "https://api.twilio.com").replaceAll("/+$", "");
        String accountSid = config.setting("accountSid");
        String authToken = config.setting("authToken");
        String fromNumber = config.setting("fromNumber");

        String basicAuth = Base64.getEncoder().encodeToString(
                (accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8)
        );

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", notification.destination());
        form.add("From", fromNumber);
        form.add("Body", notification.content().body());
        String statusCallbackUrl = config.setting("statusCallbackUrl");
        if (statusCallbackUrl != null && !statusCallbackUrl.isBlank()) {
            form.add("StatusCallback", statusCallbackUrl.trim());
        }

        try {
            Map<String, Object> response = notificationRestClient.post()
                    .uri(baseUrl + "/2010-04-01/Accounts/" + accountSid + "/Messages.json")
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + basicAuth)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);

            String sid = response != null && response.get("sid") != null
                    ? String.valueOf(response.get("sid"))
                    : "twilio-" + UUID.randomUUID();

            return NotificationDispatchResult.builder()
                    .providerCode(config.getCode())
                    .providerType(ProviderType.TWILIO)
                    .providerMessageId(sid)
                    .rawResponse(response != null ? response.toString() : "OK")
                    .build();
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() >= 500 || ex.getStatusCode().value() == 429;
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Twilio HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString(),
                    retryable,
                    ex
            );
        } catch (Exception ex) {
            throw new ProviderDeliveryException(
                    config.getCode(),
                    "Erro de comunicação com Twilio: " + ex.getMessage(),
                    true,
                    ex
            );
        }
    }
}
