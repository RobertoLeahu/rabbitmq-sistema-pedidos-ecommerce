package com.example.order_api.rabbitmq.messaging;

import com.example.order_api.rabbitmq.dto.OrderEventDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class OrderEventProducer {

    private final RabbitTemplate rabbitTemplate;

    @Value("${rabbitmq.exchange.name}")
    private String exchangeName;

    public OrderEventProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void sendOrderEvent(OrderEventDTO event){
        rabbitTemplate.convertAndSend(exchangeName, "", event);
        log.info("[MENSAJERIA] Evento de pedido enviado al Exchange.");
    }
}