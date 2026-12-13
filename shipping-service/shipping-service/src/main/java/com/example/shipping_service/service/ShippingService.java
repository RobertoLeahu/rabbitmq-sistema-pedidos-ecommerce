package com.example.shipping_service.service;

import com.example.shipping_service.model.ShippingOrder;
import com.example.shipping_service.rabbitmq.dto.OrderEventDTO;
import com.example.shipping_service.rabbitmq.dto.OrderResultEventDTO;
import com.example.shipping_service.repository.ShippingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShippingService {

    private final ShippingRepository shippingRepository;

    public void createShipment(OrderEventDTO event) {
        log.info("[ENVÍOS] Generando etiqueta logística para el pedido ID: {}", event.getOrderId());

        String trackingNumber = "TRK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ShippingOrder shipment = ShippingOrder.builder()
                .orderId(event.getOrderId())
                .trackingNumber(trackingNumber)
                .shippingAddress(event.getShippingAddress())
                .status("READY_FOR_DISPATCH")
                .createdAt(LocalDateTime.now())
                .build();

        shippingRepository.save(shipment);
        log.info("[ENVÍOS] Orden de envío generada con Tracking: {} hacia '{}'", trackingNumber, event.getShippingAddress());
    }

    public void cancelShipment(OrderResultEventDTO resultEvent){
        log.warn("[SAGA - ENVÍOS] Recibida orden de anulación para el pedido ID: {}", resultEvent.getOrderId());

        shippingRepository.findByOrderId(resultEvent.getOrderId()).ifPresent(shippingOrder -> {
            shippingOrder.setStatus("CANCELLED");
            shippingRepository.save(shippingOrder);
            log.warn("[SAGA - ENVÍOS] ROLLBACK COMPLETADO: El envío con Tracking {} ha sido anulado (CANCELLED).", shippingOrder.getTrackingNumber());
        });
    }

    public List<ShippingOrder> getAllShipments() {
        return shippingRepository.findAll();
    }
}