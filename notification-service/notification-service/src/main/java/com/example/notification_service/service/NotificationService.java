package com.example.notification_service.service;

import com.example.notification_service.model.NotificationLog;
import com.example.notification_service.rabbitmq.dto.OrderEventDTO;
import com.example.notification_service.rabbitmq.dto.OrderResultEventDTO;
import com.example.notification_service.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public void sendOrderConfirmation(OrderEventDTO event) {
        log.info("[NOTIFICACIÓN] Preparando correo para el cliente: {}", event.getCustomerEmail());

        String emailBody = String.format("Hola, tu pedido #%d de %d x %s por un total de $%.2f está en proceso.",
                event.getOrderId(), event.getQuantity(), event.getProductCode(), event.getTotalPrice());

        NotificationLog logEntry = NotificationLog.builder()
                .orderId(event.getOrderId())
                .recipientEmail(event.getCustomerEmail())
                .message(emailBody)
                .sentAt(LocalDateTime.now())
                .build();

        notificationRepository.save(logEntry);
        log.info("[NOTIFICACIÓN] Correo enviado y registrado exitosamente: '{}'", emailBody);
    }

    public void sendOrderCancelation(OrderResultEventDTO resultEvent){
        log.warn("[SAGA - NOTIFICACIÓN] Preparando correo de cancelación para: {}", resultEvent.getCustomerEmail());

        String emailBody = String.format("Lo sentimos, tu pedido #%d ha sido CANCELADO. Motivo: %s.", resultEvent.getOrderId(), resultEvent.getReason());

        NotificationLog logEntry = NotificationLog.builder()
                .orderId(resultEvent.getOrderId())
                .recipientEmail(resultEvent.getCustomerEmail())
                .message(emailBody)
                .sentAt(LocalDateTime.now())
                .build();

        notificationRepository.save(logEntry);
        log.warn("[SAGA - NOTIFICACIÓN] Correo de disculpa enviado: '{}'", emailBody);
    }


    public List<NotificationLog> getAllNotifications() {
        return notificationRepository.findAll();
    }
}
