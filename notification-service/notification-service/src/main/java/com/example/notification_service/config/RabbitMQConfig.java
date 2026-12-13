package com.example.notification_service.config;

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

    public static final String NOTIFICATION_QUEUE = "notificationQueue";
    public static final String NOTIFICATION_COMPENSATION_QUEUE = "notificationCompensationQueue";

    // Fanout Exchange
    @Bean
    public FanoutExchange ordersFanoutExchange(){ return new FanoutExchange(ORDER_FANOUT_EXCHANGE); }

    @Bean
    public DirectExchange orderSagaExchange(){ return new DirectExchange(ORDER_SAGA_EXCHANGE); }

    // Colas
    @Bean
    public Queue notificationQueue(){ return new Queue(NOTIFICATION_QUEUE, true); }

    @Bean
    public Queue notificationCompensationQueue(){ return new Queue(NOTIFICATION_COMPENSATION_QUEUE, true); }

    // Bindings
    @Bean
    public Binding notificationBinding(Queue notificationQueue, FanoutExchange ordersFanoutExchange){
        return BindingBuilder.bind(notificationQueue).to(ordersFanoutExchange);
    }

    @Bean
    public Binding notificationCompensationBinding(Queue notificationCompensationQueue, FanoutExchange ordersSagaExchange){
        return BindingBuilder.bind(notificationCompensationQueue).to(ordersSagaExchange);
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
