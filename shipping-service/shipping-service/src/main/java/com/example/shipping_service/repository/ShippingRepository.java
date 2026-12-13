package com.example.shipping_service.repository;

import com.example.shipping_service.model.ShippingOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ShippingRepository extends JpaRepository<ShippingOrder, Long> {
    Optional<ShippingOrder>findByOrderId(Long orderId);
}
