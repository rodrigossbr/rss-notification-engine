package br.com.rss.notificationengine.adapters.in.rabbitmq;

import br.com.rss.notificationengine.adapters.out.rabbitmq.NotificationQueueMessage;
import br.com.rss.notificationengine.config.RabbitConfig;
import br.com.rss.notificationengine.core.usecase.ProcessNotificationUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationQueueConsumer {

    private final ProcessNotificationUseCase processNotificationUseCase;

    @RabbitListener(queues = RabbitConfig.QUEUE_EMAIL)
    public void consumeEmail(NotificationQueueMessage message) {
        process(message);
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_SMS)
    public void consumeSms(NotificationQueueMessage message) {
        process(message);
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_WHATSAPP)
    public void consumeWhatsapp(NotificationQueueMessage message) {
        process(message);
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_PUSH)
    public void consumePush(NotificationQueueMessage message) {
        process(message);
    }

    private void process(NotificationQueueMessage message) {
        if (message == null || message.notificationId() == null) {
            log.warn("Mensagem inválida recebida da fila RabbitMQ (notificationId nulo). Ignorando.");
            return;
        }
        try {
            if (message.correlationId() != null) {
                MDC.put("requestId", message.correlationId());
            }
            MDC.put("notificationId", message.notificationId().toString());
            processNotificationUseCase.execute(message.notificationId());
        } finally {
            MDC.remove("requestId");
            MDC.remove("notificationId");
        }
    }
}
