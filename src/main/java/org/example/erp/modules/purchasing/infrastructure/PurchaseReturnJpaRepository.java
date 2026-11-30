package org.example.erp.modules.purchasing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface PurchaseReturnJpaRepository extends JpaRepository<PurchaseReturnRecord, Long> {
    List<PurchaseReturnRecord> findAllByOrderByReturnDateDescIdDesc();

    List<PurchaseReturnRecord> findByOrderIdOrderByIdDesc(long orderId);
}
