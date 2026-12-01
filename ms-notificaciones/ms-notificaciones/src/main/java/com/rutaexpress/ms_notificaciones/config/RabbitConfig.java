package com.rutaexpress.ms_notificaciones.config;

import java.util.HashMap;
import java.util.Map;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // Exchanges del caso
    public static final String TOPIC_EXCHANGE = "cmd.topic";
    public static final String DIRECT_EXCHANGE = "cmd.direct";
    public static final String DLX_EXCHANGE = "cmd.dead.dlx";

    // Colas principales del caso
    public static final String EMAIL_QUEUE = "q.cmd.email";
    public static final String WAREHOUSE_QUEUE = "q.cmd.warehouse";
    public static final String LABEL_QUEUE = "q.cmd.label";

    // Colas DLQ del caso
    public static final String EMAIL_DLQ = "q.cmd.email.dlq";
    public static final String WAREHOUSE_DLQ = "q.cmd.warehouse.dlq";
    public static final String LABEL_DLQ = "q.cmd.label.dlq";

    @Bean
    public TopicExchange commandTopicExchange() {
        return new TopicExchange(TOPIC_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange commandDirectExchange() {
        return new DirectExchange(DIRECT_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    // Colas principales con DLX apuntando a cmd.dead.dlx
    @Bean
    public Queue emailQueue() {
        return workQueue(EMAIL_QUEUE, EMAIL_DLQ);
    }

    @Bean
    public Queue warehouseQueue() {
        return workQueue(WAREHOUSE_QUEUE, WAREHOUSE_DLQ);
    }

    @Bean
    public Queue labelQueue() {
        return workQueue(LABEL_QUEUE, LABEL_DLQ);
    }

    // Colas DLQ
    @Bean
    public Queue emailDlq() {
        return new Queue(EMAIL_DLQ, true);
    }

    @Bean
    public Queue warehouseDlq() {
        return new Queue(WAREHOUSE_DLQ, true);
    }

    @Bean
    public Queue labelDlq() {
        return new Queue(LABEL_DLQ, true);
    }

    // --- BINDINGS DIRECT (cmd.direct) ---
    @Bean
    public Binding emailDirectBinding(Queue emailQueue, DirectExchange commandDirectExchange) {
        return BindingBuilder.bind(emailQueue).to(commandDirectExchange).with("email.send");
    }

    @Bean
    public Binding warehouseDirectBinding(Queue warehouseQueue, DirectExchange commandDirectExchange) {
        return BindingBuilder.bind(warehouseQueue).to(commandDirectExchange).with("warehouse.ticket");
    }

    @Bean
    public Binding labelDirectBinding(Queue labelQueue, DirectExchange commandDirectExchange) {
        return BindingBuilder.bind(labelQueue).to(commandDirectExchange).with("label.gen");
    }

    // --- BINDINGS TOPIC (cmd.topic) ---
    @Bean
    public Binding emailTopicBinding(Queue emailQueue, TopicExchange commandTopicExchange) {
        return BindingBuilder.bind(emailQueue).to(commandTopicExchange).with("email.*");
    }

    @Bean
    public Binding warehouseTopicBinding(Queue warehouseQueue, TopicExchange commandTopicExchange) {
        return BindingBuilder.bind(warehouseQueue).to(commandTopicExchange).with("warehouse.#");
    }

    @Bean
    public Binding labelTopicBinding(Queue labelQueue, TopicExchange commandTopicExchange) {
        return BindingBuilder.bind(labelQueue).to(commandTopicExchange).with("label.*");
    }

    // --- BINDINGS DLQ (cmd.dead.dlx) ---
    @Bean
    public Binding emailDlqBinding(Queue emailDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(emailDlq).to(deadLetterExchange).with(EMAIL_DLQ);
    }

    @Bean
    public Binding warehouseDlqBinding(Queue warehouseDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(warehouseDlq).to(deadLetterExchange).with(WAREHOUSE_DLQ);
    }

    @Bean
    public Binding labelDlqBinding(Queue labelDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(labelDlq).to(deadLetterExchange).with(LABEL_DLQ);
    }

    private Queue workQueue(String name, String deadLetterRoutingKey) {
        Map<String, Object> arguments = new HashMap<>();
        arguments.put("x-dead-letter-exchange", DLX_EXCHANGE);
        arguments.put("x-dead-letter-routing-key", deadLetterRoutingKey);
        return new Queue(name, true, false, false, arguments);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter jsonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setDefaultRequeueRejected(false);

        // Reintentos con backoff exponencial (2s -> 4s -> 8s) y envío a DLQ al fallar los 3 intentos
        factory.setAdviceChain(
                RetryInterceptorBuilder.stateless()
                        .maxAttempts(3)
                        .backOffOptions(2000, 2.0, 10000)
                        .recoverer(new RejectAndDontRequeueRecoverer())
                        .build()
        );
        return factory;
    }
}