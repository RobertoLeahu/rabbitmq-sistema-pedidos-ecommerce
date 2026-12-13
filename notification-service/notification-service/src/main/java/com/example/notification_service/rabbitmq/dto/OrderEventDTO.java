package com.example.notification_service.rabbitmq.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderEventDTO {
    private Long orderId;
    private String productCode;
    private Integer quantity;
    private Double totalPrice;
    private String customerEmail;
    private String shippingAddress;
}
