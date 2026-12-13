package com.example.inventory_service.rabbitmq.messaging;

import com.example.inventory_service.rabbitmq.config.RabbitMQConfig;
import com.example.inventory_service.rabbitmq.dto.OrderEventDTO;
import com.example.inventory_service.service.InventoryService;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import org.springframework.amqp.rabbit.annotation.Argument;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class OrderEventConsumer {

    private final InventoryService inventoryService;

    @RabbitListener(queues = RabbitMQConfig.INVENTORY_QUEUE)
    public void consumeOrderEvent(OrderEventDTO event){
        inventoryService.deductStock(event);
    }

    @RabbitListener( queues = RabbitMQConfig.FAILED_ORDERS_QUEUE)
    public void consumeFailedOrder(OrderEventDTO event){ inventoryService.registerFailedOrderRecord(event); }
}
