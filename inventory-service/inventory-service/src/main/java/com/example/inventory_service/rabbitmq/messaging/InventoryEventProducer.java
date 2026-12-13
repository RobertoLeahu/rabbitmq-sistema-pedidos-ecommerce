package com.example.inventory_service.rabbitmq.messaging;

import com.example.inventory_service.rabbitmq.dto.OrderResultEventDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class InventoryEventProducer {

    private final RabbitTemplate rabbitTemplate;

    // Nombres del Exchange y las Routing Keys
    public static final String ORDER_SAGA_EXCHANGE = "orderSagaDirectExchange";
    public static final String ROUTING_KEY_CONFIRMED = "order.confirmed";
    public static final String ROUTING_KEY_REJECTED = "order.rejected";

    public InventoryEventProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void sendOrderConfirmation(OrderResultEventDTO event){
        rabbitTemplate.convertAndSend(ORDER_SAGA_EXCHANGE, ROUTING_KEY_CONFIRMED, event);
        log.info("[Producer] Confirmación de stock enviada para la orden. Routing Key: {}", ROUTING_KEY_CONFIRMED);
    }

    public void sendOrderRejection(OrderResultEventDTO event){
        rabbitTemplate.convertAndSend(ORDER_SAGA_EXCHANGE, ROUTING_KEY_REJECTED, event);
        log.info("[Producer] Rechazo de stock enviada para la orden. Routing Key: {}", ROUTING_KEY_REJECTED);
    }
}
