package com.example.shipping_service.rabbitmq.messaging;

import com.example.shipping_service.config.RabbitMQConfig;
import com.example.shipping_service.rabbitmq.dto.OrderEventDTO;
import com.example.shipping_service.rabbitmq.dto.OrderResultEventDTO;
import com.example.shipping_service.service.ShippingService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class OrderEventConsume {

    private final ShippingService shippingService;

    public OrderEventConsume(ShippingService shippingService) {
        this.shippingService = shippingService;
    }

    @RabbitListener( queues = RabbitMQConfig.SHIPPING_QUEUE)
    public void consumeOrderEvent(OrderEventDTO event){
        shippingService.createShipment(event);
    }

    @RabbitListener( queues = RabbitMQConfig.SHIPPING_COMPENSATION_QUEUE)
    public void consumeResultEvent(OrderResultEventDTO resultEvent){ shippingService.cancelShipment(resultEvent); }
}
