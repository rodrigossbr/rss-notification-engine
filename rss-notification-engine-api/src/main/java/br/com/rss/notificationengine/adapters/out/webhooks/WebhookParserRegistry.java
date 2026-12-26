package br.com.rss.notificationengine.adapters.out.webhooks;

import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.ports.out.InboundWebhookParserStrategy;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class WebhookParserRegistry {

    private final Map<ProviderType, InboundWebhookParserStrategy> strategies = new EnumMap<>(ProviderType.class);

    public WebhookParserRegistry(List<InboundWebhookParserStrategy> strategyList) {
        for (InboundWebhookParserStrategy strategy : strategyList) {
            strategies.put(strategy.getType(), strategy);
        }
    }

    public InboundWebhookParserStrategy getRequired(ProviderType type) {
        InboundWebhookParserStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new BusinessException("O tipo de provedor " + type + " não suporta recebimento de webhooks.");
        }
        return strategy;
    }
}
