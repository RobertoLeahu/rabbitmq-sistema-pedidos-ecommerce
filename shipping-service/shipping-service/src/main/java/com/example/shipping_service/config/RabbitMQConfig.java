package com.example.shipping_service.config;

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

    public static final String SHIPPING_QUEUE = "shippingQueue";
    public static final String SHIPPING_COMPENSATION_QUEUE = "shippingCompensationQueue";

    // Fanout Exchange
    @Bean
    public FanoutExchange ordersFanoutExchange(){ return new FanoutExchange(ORDER_FANOUT_EXCHANGE); }

    @Bean
    public DirectExchange orderSagaExchange(){ return new DirectExchange(ORDER_SAGA_EXCHANGE); }

    // Colas
    @Bean
    public Queue shippingQueue(){ return new Queue(SHIPPING_QUEUE, true); }

    @Bean
    public Queue shippingCompensationQueue(){ return new Queue(SHIPPING_COMPENSATION_QUEUE, true); }

    // Bindings
    @Bean
    public Binding shippingBinding(Queue shippingQueue, FanoutExchange ordersFanoutExchange){
        return BindingBuilder.bind(shippingQueue).to(ordersFanoutExchange);
    }

    @Bean
    public Binding shippingCompensationBinding(Queue shippingCompensationQueue, FanoutExchange orderSagaExchange){
        return BindingBuilder.bind(shippingCompensationQueue).to(orderSagaExchange);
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
