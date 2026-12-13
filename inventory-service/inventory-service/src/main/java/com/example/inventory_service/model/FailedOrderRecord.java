package com.example.inventory_service.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "failed_orders")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FailedOrderRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private String productCode;
    private Integer requestedQuantity;
    private String customerEmail;
    private String reason;
    private LocalDateTime failedAt;
}

