package com.example.order_api.rabbitmq.messaging;

import com.example.order_api.rabbitmq.config.RabbitMQConfig;
import com.example.order_api.rabbitmq.dto.OrderResultEventDTO;
import com.example.order_api.service.OrderService;
import lombok.AllArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class OrderResultEventConsume {

    private final OrderService orderService;

    @RabbitListener( queues = RabbitMQConfig.ORDER_STATUS_QUEUE)
    public void consumeOrderResultEvent(OrderResultEventDTO eventResult){
        orderService.updateOrderStatus(eventResult);
    }
}
