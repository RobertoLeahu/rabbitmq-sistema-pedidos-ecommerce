package com.example.inventory_service.controller;

import com.example.inventory_service.model.FailedOrderRecord;
import com.example.inventory_service.model.InventoryItem;
import com.example.inventory_service.repository.FailedOrderRepository;
import com.example.inventory_service.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventoryService;

    @GetMapping
    public List<InventoryItem> getInventory() { return inventoryService.getAllInventory(); }

    @GetMapping("/failed-orders")
    public List<FailedOrderRecord> getFailedOrders(){ return inventoryService.getAllFailedOrders(); }
}