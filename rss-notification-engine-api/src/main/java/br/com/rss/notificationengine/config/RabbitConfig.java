package br.com.rss.notificationengine.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE_MAIN = "notification.exchange";
    public static final String EXCHANGE_RETRY = "notification.retry.exchange";
    public static final String EXCHANGE_DLX = "notification.dlx";

    public static final String QUEUE_EMAIL = "q.notifications.email";
    public static final String QUEUE_SMS = "q.notifications.sms";
    public static final String QUEUE_WHATSAPP = "q.notifications.whatsapp";
    public static final String QUEUE_PUSH = "q.notifications.push";

    public static final String QUEUE_EMAIL_RETRY = "q.notifications.email.retry";
    public static final String QUEUE_SMS_RETRY = "q.notifications.sms.retry";
    public static final String QUEUE_WHATSAPP_RETRY = "q.notifications.whatsapp.retry";
    public static final String QUEUE_PUSH_RETRY = "q.notifications.push.retry";

    public static final String QUEUE_EMAIL_DLQ = "q.notifications.email.dlq";
    public static final String QUEUE_SMS_DLQ = "q.notifications.sms.dlq";
    public static final String QUEUE_WHATSAPP_DLQ = "q.notifications.whatsapp.dlq";
    public static final String QUEUE_PUSH_DLQ = "q.notifications.push.dlq";

    @Bean
    public JacksonJsonMessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public TopicExchange notificationExchange() {
        return new TopicExchange(EXCHANGE_MAIN, true, false);
    }

    @Bean
    public TopicExchange notificationRetryExchange() {
        return new TopicExchange(EXCHANGE_RETRY, true, false);
    }

    @Bean
    public TopicExchange notificationDeadLetterExchange() {
        return new TopicExchange(EXCHANGE_DLX, true, false);
    }

    @Bean
    public Queue emailQueue() {
        return mainQueue(QUEUE_EMAIL, "notification.dlq.email");
    }

    @Bean
    public Queue smsQueue() {
        return mainQueue(QUEUE_SMS, "notification.dlq.sms");
    }

    @Bean
    public Queue whatsappQueue() {
        return mainQueue(QUEUE_WHATSAPP, "notification.dlq.whatsapp");
    }

    @Bean
    public Queue pushQueue() {
        return mainQueue(QUEUE_PUSH, "notification.dlq.push");
    }

    @Bean
    public Queue emailRetryQueue() {
        return retryQueue(QUEUE_EMAIL_RETRY, "notification.email");
    }

    @Bean
    public Queue smsRetryQueue() {
        return retryQueue(QUEUE_SMS_RETRY, "notification.sms");
    }

    @Bean
    public Queue whatsappRetryQueue() {
        return retryQueue(QUEUE_WHATSAPP_RETRY, "notification.whatsapp");
    }

    @Bean
    public Queue pushRetryQueue() {
        return retryQueue(QUEUE_PUSH_RETRY, "notification.push");
    }

    @Bean
    public Queue emailDlq() {
        return QueueBuilder.durable(QUEUE_EMAIL_DLQ).build();
    }

    @Bean
    public Queue smsDlq() {
        return QueueBuilder.durable(QUEUE_SMS_DLQ).build();
    }

    @Bean
    public Queue whatsappDlq() {
        return QueueBuilder.durable(QUEUE_WHATSAPP_DLQ).build();
    }

    @Bean
    public Queue pushDlq() {
        return QueueBuilder.durable(QUEUE_PUSH_DLQ).build();
    }

    @Bean
    public Binding emailBinding(Queue emailQueue, TopicExchange notificationExchange) {
        return BindingBuilder.bind(emailQueue).to(notificationExchange).with("notification.email.#");
    }

    @Bean
    public Binding smsBinding(Queue smsQueue, TopicExchange notificationExchange) {
        return BindingBuilder.bind(smsQueue).to(notificationExchange).with("notification.sms.#");
    }

    @Bean
    public Binding whatsappBinding(Queue whatsappQueue, TopicExchange notificationExchange) {
        return BindingBuilder.bind(whatsappQueue).to(notificationExchange).with("notification.whatsapp.#");
    }

    @Bean
    public Binding pushBinding(Queue pushQueue, TopicExchange notificationExchange) {
        return BindingBuilder.bind(pushQueue).to(notificationExchange).with("notification.push.#");
    }

    @Bean
    public Binding emailRetryBinding(Queue emailRetryQueue, TopicExchange notificationRetryExchange) {
        return BindingBuilder.bind(emailRetryQueue).to(notificationRetryExchange).with("notification.retry.email.#");
    }

    @Bean
    public Binding smsRetryBinding(Queue smsRetryQueue, TopicExchange notificationRetryExchange) {
        return BindingBuilder.bind(smsRetryQueue).to(notificationRetryExchange).with("notification.retry.sms.#");
    }

    @Bean
    public Binding whatsappRetryBinding(Queue whatsappRetryQueue, TopicExchange notificationRetryExchange) {
        return BindingBuilder.bind(whatsappRetryQueue)
                .to(notificationRetryExchange)
                .with("notification.retry.whatsapp.#");
    }

    @Bean
    public Binding pushRetryBinding(Queue pushRetryQueue, TopicExchange notificationRetryExchange) {
        return BindingBuilder.bind(pushRetryQueue).to(notificationRetryExchange).with("notification.retry.push.#");
    }

    @Bean
    public Binding emailDlqBinding(Queue emailDlq, TopicExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(emailDlq).to(notificationDeadLetterExchange).with("notification.dlq.email.#");
    }

    @Bean
    public Binding smsDlqBinding(Queue smsDlq, TopicExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(smsDlq).to(notificationDeadLetterExchange).with("notification.dlq.sms.#");
    }

    @Bean
    public Binding whatsappDlqBinding(Queue whatsappDlq, TopicExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(whatsappDlq).to(notificationDeadLetterExchange).with("notification.dlq.whatsapp.#");
    }

    @Bean
    public Binding pushDlqBinding(Queue pushDlq, TopicExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(pushDlq).to(notificationDeadLetterExchange).with("notification.dlq.push.#");
    }

    private Queue mainQueue(String queueName, String dlqRoutingKey) {
        return QueueBuilder.durable(queueName)
                .withArgument("x-dead-letter-exchange", EXCHANGE_DLX)
                .withArgument("x-dead-letter-routing-key", dlqRoutingKey)
                .build();
    }

    private Queue retryQueue(String queueName, String targetRoutingKey) {
        return QueueBuilder.durable(queueName)
                .withArgument("x-dead-letter-exchange", EXCHANGE_MAIN)
                .withArgument("x-dead-letter-routing-key", targetRoutingKey)
                .build();
    }
}
