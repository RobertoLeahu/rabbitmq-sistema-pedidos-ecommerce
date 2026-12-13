package com.example.inventory_service.service;

import com.example.inventory_service.exceptions.InsufficientStockException;
import com.example.inventory_service.model.FailedOrderRecord;
import com.example.inventory_service.model.InventoryItem;
import com.example.inventory_service.rabbitmq.dto.OrderEventDTO;
import com.example.inventory_service.rabbitmq.dto.OrderResultEventDTO;
import com.example.inventory_service.rabbitmq.messaging.InventoryEventProducer;
import com.example.inventory_service.repository.FailedOrderRepository;
import com.example.inventory_service.repository.InventoryRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final FailedOrderRepository failedOrderRepository;
    private final InventoryEventProducer inventoryEventProducer;

    // Precarga de datos iniciales en H2 para poder probar directamente
    @PostConstruct
    public void initData() {
        inventoryRepository.save(new InventoryItem(null, "PROD-001", 100));
        inventoryRepository.save(new InventoryItem(null, "PROD-002", 50));
        log.info("Inventario inicial cargado: PROD-001 (100 uds), PROD-002 (50 uds)");
    }

    public void deductStock(OrderEventDTO event) {
        log.info("[INVENTARIO] Procesando reducción de stock para el pedido ID: {}", event.getOrderId());

        InventoryItem item = inventoryRepository.findByProductCode(event.getProductCode())
                .orElseThrow(() -> new InsufficientStockException("El producto " + event.getProductCode() + " no existe en el catálogo."));

        // Validacion de stock
        if (item.getAvailableStock() < event.getQuantity()) {
            log.error("[INVENTARIO - ERROR] Stock insuficiente para {}. Solicitado: {}, Disponible: {}", event.getProductCode(), event.getQuantity(), item.getAvailableStock());
            throw new InsufficientStockException("Stock insuficiente para " + event.getProductCode() + ". Solicitado: " + event.getQuantity() + ", Disponible: " + item.getAvailableStock());
        }

        int newStock = item.getAvailableStock() - event.getQuantity();
        item.setAvailableStock(newStock);
        inventoryRepository.save(item);

        log.info("[INVENTARIO] Stock actualizado para {}: {} unidades restantes.", item.getProductCode(), item.getAvailableStock());

        // Crear el resultado del evento
        OrderResultEventDTO successResult = new OrderResultEventDTO(
                event.getOrderId(),
                "CONFIRMED",
                "Stock reservado correctamente",
                event.getCustomerEmail()
        );

        // [RabbitMQ - SAGA] Publicar 'successResult' al Exchange de Saga con la routing key "order.confirmed"
        inventoryEventProducer.sendOrderConfirmation(successResult);
    }

    public void registerFailedOrderRecord(OrderEventDTO event){
        log.warn("[DLQ - RESCATE] Recibido pedido fallido ID: {} tras agotar todos los reintentos.", event.getOrderId());

        String failureReason = "Stock insuficiente para cubrir las " + event.getQuantity() + " unidades de " + event.getProductCode();

        // Crear el Record
        FailedOrderRecord failedOrderRecordrecord = FailedOrderRecord.builder()
                .orderId(event.getOrderId())
                .productCode(event.getProductCode())
                .requestedQuantity(event.getQuantity())
                .customerEmail(event.getCustomerEmail())
                .reason(failureReason)
                .failedAt(LocalDateTime.now())
                .build();

        failedOrderRepository.save(failedOrderRecordrecord);
        log.warn("[DLQ - RESCATE] Incidencia registrada en base de datos para auditoría (Order ID: {}).", event.getOrderId());

        // Construcción del evento de compensación (Rollback)
        OrderResultEventDTO rejectResult = new OrderResultEventDTO(
                event.getOrderId(),
                "REJECTED",
                failureReason,
                event.getCustomerEmail()
        );

        // [RabbitMQ - SAGA] Publicar 'rejectResult' al Exchange de Saga con la routing key "order.rejected"
        inventoryEventProducer.sendOrderRejection(rejectResult);
    }

    public List<InventoryItem> getAllInventory(){ return inventoryRepository.findAll(); }

    public List<FailedOrderRecord> getAllFailedOrders(){ return failedOrderRepository.findAll(); }
}
