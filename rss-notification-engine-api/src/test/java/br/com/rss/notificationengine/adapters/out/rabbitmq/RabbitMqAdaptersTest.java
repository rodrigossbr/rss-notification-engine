package br.com.rss.notificationengine.adapters.out.rabbitmq;

import br.com.rss.notificationengine.adapters.in.rabbitmq.NotificationQueueConsumer;
import br.com.rss.notificationengine.config.RabbitConfig;
import br.com.rss.notificationengine.core.domain.NotificationLog;
import br.com.rss.notificationengine.core.domain.enums.NotificationChannel;
import br.com.rss.notificationengine.core.usecase.ProcessNotificationUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitMqAdaptersTest {

    @Mock
    private RabbitTemplate rabbitTemplate;
    @Mock
    private ProcessNotificationUseCase processNotificationUseCase;

    @Test
    void shouldPublishMainRetryAndDlqMessagesWithLowercaseRoutingKeys() {
        RabbitNotificationBrokerAdapter broker = new RabbitNotificationBrokerAdapter(rabbitTemplate);
        NotificationLog notification = NotificationLog.builder()
                .id(UUID.randomUUID())
                .sendId(UUID.randomUUID())
                .channel(NotificationChannel.WHATSAPP)
                .build();

        MDC.put("requestId", "req-123");
        try {
            broker.publish(notification);
            broker.publishRetry(notification, 5000L);
            broker.publishToDlq(notification, "Max attempts");
        } finally {
            MDC.remove("requestId");
        }

        ArgumentCaptor<MessagePostProcessor> mainPost = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE_MAIN),
                eq("notification.whatsapp"),
                any(NotificationQueueMessage.class),
                mainPost.capture()
        );
        Message m1 = mainPost.getValue().postProcessMessage(new Message(new byte[0], new MessageProperties()));
        assertThat(m1.getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);

        ArgumentCaptor<MessagePostProcessor> retryPost = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE_RETRY),
                eq("notification.retry.whatsapp"),
                any(NotificationQueueMessage.class),
                retryPost.capture()
        );
        Message m2 = retryPost.getValue().postProcessMessage(new Message(new byte[0], new MessageProperties()));
        assertThat(m2.getMessageProperties().getExpiration()).isEqualTo("5000");

        ArgumentCaptor<MessagePostProcessor> dlqPost = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE_DLX),
                eq("notification.dlq.whatsapp"),
                any(NotificationQueueMessage.class),
                dlqPost.capture()
        );
        Message m3 = dlqPost.getValue().postProcessMessage(new Message(new byte[0], new MessageProperties()));
        assertThat(m3.getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
    }

    @Test
    void shouldConsumeAllChannelQueuesAndIgnoreNullMessages() {
        NotificationQueueConsumer consumer = new NotificationQueueConsumer(processNotificationUseCase);
        UUID id = UUID.randomUUID();
        NotificationQueueMessage msg = new NotificationQueueMessage(
                id,
                UUID.randomUUID(),
                NotificationChannel.EMAIL,
                "corr-1",
                null
        );

        consumer.consumeEmail(msg);
        consumer.consumeSms(msg);
        consumer.consumeWhatsapp(msg);
        consumer.consumePush(msg);
        consumer.consumeEmail(null);
        consumer.consumeSms(new NotificationQueueMessage(null, null, null, null, null));

        verify(processNotificationUseCase, times(4)).execute(id);
        verify(processNotificationUseCase, never()).execute(null);
        assertThat(MDC.get("requestId")).isNull();
        assertThat(MDC.get("notificationId")).isNull();
    }
}
