package com.dentaljc.dental_inventory.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.dentaljc.dental_inventory.service.SupplyService;

import jakarta.validation.Valid;

import com.dentaljc.dental_inventory.domain.Supply;
import org.springframework.web.bind.annotation.PutMapping;

@RestController
@RequestMapping("/api/supplies/v1")
public class SupplyController {

    private final SupplyService supplyService;

    public SupplyController(SupplyService supplyService) {
        this.supplyService = supplyService;
    }

    @GetMapping("/{id}")
    public Supply getSupplyById(@PathVariable Long id) {
        return supplyService.getSupplyById(id);
    }

    @PostMapping
    public Supply createSupply(@Valid @RequestBody Supply supply) {
        return supplyService.createSupply(supply);
    }

    @PutMapping("/{id}")
    public Supply updateSupply(@PathVariable Long id, @Valid @RequestBody Supply supply) {
        return supplyService.updateSupply(id, supply);
    }

    @DeleteMapping("/{id}")
    public void deleteSupply(@PathVariable Long id) {
        supplyService.deleteSupply(id);
    }

    @GetMapping
    public List<Supply> getAllSupplies() {
        return supplyService.getAllSupplies();
    }

    @GetMapping("/critical")
    public List<Supply> getCriticalSupplies() {
        return supplyService.getCriticalSupplies();
    }

    @GetMapping("/low-stock/{threshold}")
    public List<Supply> getSuppliesBelowStock(@PathVariable int threshold) {
        return supplyService.getSuppliesBelowStock(threshold);
    }

}
