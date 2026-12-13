package com.example.inventory_service.repository;

import com.example.inventory_service.model.FailedOrderRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailedOrderRepository extends JpaRepository<FailedOrderRecord, Long> {
}
