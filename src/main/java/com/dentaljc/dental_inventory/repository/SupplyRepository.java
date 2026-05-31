package com.dentaljc.dental_inventory.repository;

import com.dentaljc.dental_inventory.domain.Supply;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupplyRepository extends JpaRepository<Supply, Long> {

    List<Supply> findByStockLessThan(Integer stock);

    List<Supply> findByCriticalTrue();
}
