package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.enums.ProviderType;
import br.com.rss.notificationengine.core.exception.BusinessException;
import br.com.rss.notificationengine.core.ports.out.NotificationProviderStrategy;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class ProviderStrategyRegistry {

    private final Map<ProviderType, NotificationProviderStrategy> strategies = new EnumMap<>(ProviderType.class);

    public ProviderStrategyRegistry(List<NotificationProviderStrategy> strategyList) {
        for (NotificationProviderStrategy strategy : strategyList) {
            strategies.put(strategy.getType(), strategy);
        }
    }

    public NotificationProviderStrategy getStrategy(ProviderType type) {
        NotificationProviderStrategy strategy = strategies.get(type);
        if (strategy == null) {
            throw new BusinessException("Nenhuma estratégia registrada para o provedor: " + type);
        }
        return strategy;
    }
}
