package com.example.inventory_service.rabbitmq.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Nombres de los Exchange y las Colas
    public static final String ORDER_FANOUT_EXCHANGE = "orderFanoutExchange";
    public static final String FAILED_ORDERS_EXCHANGE = "failedOrdersExchange";
    public static final String ORDER_SAGA_EXCHANGE = "orderSagaDirectExchange";

    public static final String INVENTORY_QUEUE = "inventoryQueue";
    public static final String FAILED_ORDERS_QUEUE = "failedOrdersQueue";

    // Inventory Fanout Exchange & Dead Letter Fanout Exchange & Order Saga Exchange
    @Bean
    public FanoutExchange ordersFanoutExchange(){ return new FanoutExchange(ORDER_FANOUT_EXCHANGE); }

    @Bean
    public FanoutExchange failedOrdersFanoutExchange(){ return new FanoutExchange(FAILED_ORDERS_EXCHANGE); }

    @Bean
    public DirectExchange orderSagaExchange(){ return new DirectExchange(ORDER_SAGA_EXCHANGE); }

    // inventoryQueue & failedOrdersQueue
    @Bean
    public Queue inventoryQueue(){
        return QueueBuilder.durable(INVENTORY_QUEUE)
                .withArgument("x-dead-letter-exchange", FAILED_ORDERS_EXCHANGE)
                .build();
    }

    @Bean
    public Queue failedOrdersQueue(){ return new Queue(FAILED_ORDERS_QUEUE, true); }

    // Bindings
    @Bean
    public Binding inventoryBinding(Queue inventoryQueue, FanoutExchange ordersFanoutExchange){
        return BindingBuilder.bind(inventoryQueue).to(ordersFanoutExchange);
    }
    @Bean
    public Binding failedOrdersBinding(Queue failedOrdersQueue, FanoutExchange failedOrdersFanoutExchange){
        return BindingBuilder.bind(failedOrdersQueue).to(failedOrdersFanoutExchange);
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
