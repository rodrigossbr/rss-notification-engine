package br.com.rss.notificationengine.adapters.out.rabbitmq;

import br.com.rss.notificationengine.config.RabbitConfig;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.ports.out.NotificationBrokerPort;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RabbitNotificationBrokerAdapter implements NotificationBrokerPort {

    private final RabbitTemplate rabbitTemplate;

    @Override
    public void publish(NotificationLog notification) {
        String routingKey = "notification." + notification.channel().getRoutingSegment();
        NotificationQueueMessage payload = new NotificationQueueMessage(
                notification.id(),
                notification.sendId(),
                notification.channel(),
                MDC.get("requestId"),
                null
        );
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_MAIN, routingKey, payload, message -> {
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            return message;
        });
    }

    @Override
    public void publishRetry(NotificationLog notification, long delayMs) {
        String routingKey = "notification.retry." + notification.channel().getRoutingSegment();
        NotificationQueueMessage payload = new NotificationQueueMessage(
                notification.id(),
                notification.sendId(),
                notification.channel(),
                MDC.get("requestId"),
                null
        );
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_RETRY, routingKey, payload, message -> {
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            message.getMessageProperties().setExpiration(String.valueOf(Math.max(1000L, delayMs)));
            return message;
        });
    }

    @Override
    public void publishToDlq(NotificationLog notification, String reason) {
        String routingKey = "notification.dlq." + notification.channel().getRoutingSegment();
        NotificationQueueMessage payload = new NotificationQueueMessage(
                notification.id(),
                notification.sendId(),
                notification.channel(),
                MDC.get("requestId"),
                reason
        );
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_DLX, routingKey, payload, message -> {
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            return message;
        });
    }
}
