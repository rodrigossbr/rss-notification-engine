package br.com.rss.notificationengine.core.ports.out;

import br.com.rss.notificationengine.core.domain.InboundWebhookEvent;
import br.com.rss.notificationengine.core.domain.ProviderConfig;
import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;

import java.util.List;
import java.util.Map;

public interface InboundWebhookParserStrategy {

    ProviderType getType();

    default String verifyChallenge(ProviderConfig config, Map<String, String> queryParams) {
        throw new BusinessException("O provedor do tipo " + getType()
                + " não utiliza verificação GET de desafio de webhook.");
    }

    List<InboundWebhookEvent> verifyAndParse(
            ProviderConfig config,
            String requestUrl,
            Map<String, String> headers,
            Map<String, String> formParams,
            String rawBody
    );
}
