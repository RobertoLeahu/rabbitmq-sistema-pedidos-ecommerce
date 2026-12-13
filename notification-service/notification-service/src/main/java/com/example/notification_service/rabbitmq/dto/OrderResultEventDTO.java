package com.example.notification_service.rabbitmq.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderResultEventDTO {
    private Long orderId;
    private String status; // "CONFIRMED" o "REJECTED"
    private String reason;
    private String customerEmail;
}

