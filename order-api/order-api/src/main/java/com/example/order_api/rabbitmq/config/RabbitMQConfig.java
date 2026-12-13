package com.example.order_api.rabbitmq.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Nombres del Exchange y las Colas
    public static final String ORDER_FANOUT_EXCHANGE = "orderFanoutExchange";
    public static final String ORDER_SAGA_EXCHANGE = "orderSagaDirectExchange";

    public static final String ORDER_STATUS_QUEUE = "orderStatusQueue ";

    // Routing Keys
    public static final String ROUTING_KEY_CONFIRMED_ORDER = "order.confirmed";
    public static final String ROUTING_KEY_REJECTED_ORDER = "order.rejected";

    // Exchange
    @Bean
    public FanoutExchange ordersFanoutExchange(){ return new FanoutExchange(ORDER_FANOUT_EXCHANGE); }

    @Bean
    public DirectExchange orderSagaExchange(){ return new DirectExchange(ORDER_SAGA_EXCHANGE); }

    // Colas
    @Bean
    public Queue orderStatusQueue(){ return new Queue(ORDER_STATUS_QUEUE, true); }

    // Bindings
    @Bean
    public Binding orderConfirmedBinding(Queue orderStatusQueue, DirectExchange orderSagaExchange) {
        return BindingBuilder.bind(orderStatusQueue)
                .to(orderSagaExchange)
                .with(ROUTING_KEY_CONFIRMED_ORDER);
    }

    @Bean
    public Binding orderRejectedBinding(Queue orderStatusQueue, DirectExchange orderSagaExchange) {
        return BindingBuilder.bind(orderStatusQueue)
                .to(orderSagaExchange)
                .with(ROUTING_KEY_REJECTED_ORDER);
    }

    // Convertidor de mensajes y template
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter("*");
    }

    @Bean
    public RabbitTemplate rabbitTemplate(final ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(jsonMessageConverter());
        return rabbitTemplate;
    }
}
