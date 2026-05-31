package com.dentaljc.dental_inventory.service;

import com.dentaljc.dental_inventory.exception.ResourceNotFoundException;
import com.dentaljc.dental_inventory.domain.Supply;
import com.dentaljc.dental_inventory.repository.SupplyRepository;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class SupplyService {
    private final SupplyRepository supplyRepository;

    public SupplyService(SupplyRepository supplyRepository) {
        this.supplyRepository = supplyRepository;
    }

    public Supply getSupplyById(Long id) {
        return supplyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supply not found with id: " + id));
    }

    public List<Supply> getAllSupplies() {
        return supplyRepository.findAll();
    }

    private void updateCriticalStatus(Supply supply) {
        supply.setCritical(supply.getStock() <= supply.getMinimumStock());
    }

    public Supply createSupply(Supply supply) {
        updateCriticalStatus(supply);
        return supplyRepository.save(supply);
    }

    public void deleteSupply(Long id) {
        supplyRepository.deleteById(id);
    }

    public List<Supply> getSuppliesBelowStock(int threshold) {
        return supplyRepository.findByStockLessThan(threshold);
    }

    public Supply updateSupply(Long id, Supply updatedSupply) {
        Supply existing = getSupplyById(id);
        existing.setName(updatedSupply.getName());
        existing.setCategory(updatedSupply.getCategory());
        existing.setStock(updatedSupply.getStock());
        existing.setMinimumStock(updatedSupply.getMinimumStock());
        updateCriticalStatus(existing);
        return supplyRepository.save(existing);
    }

    public List<Supply> getCriticalSupplies() {
        return supplyRepository.findByCriticalTrue();
    }

}
