package com.example.notification_service.rabbitmq.messaging;

import com.example.notification_service.config.RabbitMQConfig;
import com.example.notification_service.rabbitmq.dto.OrderEventDTO;
import com.example.notification_service.rabbitmq.dto.OrderResultEventDTO;
import com.example.notification_service.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class OrderEventConsumer {

    private final NotificationService notificationService;

    public OrderEventConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener( queues = RabbitMQConfig.NOTIFICATION_QUEUE)
    public void consumeOrderEvent(OrderEventDTO event){
        notificationService.sendOrderConfirmation(event);
    }

    @RabbitListener( queues = RabbitMQConfig.NOTIFICATION_COMPENSATION_QUEUE)
    public void consumeOrderResult(OrderResultEventDTO eventResult){
        notificationService.sendOrderCancelation(eventResult);
    }
}
