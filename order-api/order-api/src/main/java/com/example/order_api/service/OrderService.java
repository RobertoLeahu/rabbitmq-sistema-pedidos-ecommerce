package com.example.order_api.service;

import com.example.order_api.model.Order;
import com.example.order_api.rabbitmq.dto.OrderEventDTO;
import com.example.order_api.rabbitmq.dto.OrderResultEventDTO;
import com.example.order_api.rabbitmq.messaging.OrderEventProducer;
import com.example.order_api.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    public final OrderEventProducer orderEventProducer;

    public Order createOrder(Order orderRequest) {
        orderRequest.setStatus("PENDING");
        orderRequest.setCreatedAt(LocalDateTime.now());

        Order savedOrder = orderRepository.save(orderRequest);
        log.info("Pedido guardado en Base de Datos con ID: {}", savedOrder.getId());

        // Construcción del evento a enviar
        OrderEventDTO event = new OrderEventDTO(
                savedOrder.getId(),
                savedOrder.getProductCode(),
                savedOrder.getQuantity(),
                savedOrder.getTotalPrice(),
                savedOrder.getCustomerEmail(),
                savedOrder.getShippingAddress()
        );

        // Publicar el objeto "event" hacia el Fanout Exchange
        orderEventProducer.sendOrderEvent(event);

        return savedOrder;
    }

    public void updateOrderStatus(OrderResultEventDTO resultEvent){
        log.info("[SAGA - ORDER-API] Recibida respuesta de inventario para Pedido ID: {} -> Estado: {}", resultEvent.getOrderId(), resultEvent.getStatus());

        orderRepository.findById(resultEvent.getOrderId())
                .ifPresent(order -> {
                    if ("CONFIRMED".equals(resultEvent.getStatus())) {
                        order.setStatus("CONFIRMED");
                        log.info("[SAGA - ORDER-API] Pedido ID: {} actualizado a CONFIRMED.", order.getId());
                    } else {
                        order.setStatus("CANCELLED");
                        log.warn("[SAGA - ORDER-API] COMPENSACIÓN APLICADA: Pedido ID: {} actualizado a CANCELLED. Motivo: {}", order.getId(), resultEvent.getReason());
                    }
                    orderRepository.save(order);
                });
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }
}
