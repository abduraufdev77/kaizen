package org.example.erp.modules.purchasing.infrastructure;

import org.example.erp.modules.purchasing.domain.PurchaseReturn;
import org.example.erp.modules.purchasing.domain.PurchaseReturnLine;
import org.example.erp.modules.purchasing.domain.PurchaseReturnRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
class JpaPurchaseReturnRepository implements PurchaseReturnRepository {
    private final PurchaseReturnJpaRepository jpa;

    JpaPurchaseReturnRepository(PurchaseReturnJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public PurchaseReturn save(PurchaseReturn p) {
        PurchaseReturnRecord r = new PurchaseReturnRecord();
        r.setNumber(p.getNumber());
        r.setOrderId(p.getOrderId());
        r.setOrderNumber(p.getOrderNumber());
        r.setSupplierId(p.getSupplierId());
        r.setSupplierName(p.getSupplierName());
        r.setReturnDate(p.getDate());
        r.setReason(p.getReason());
        r.setCreatedBy(p.getCreatedBy());
        for (PurchaseReturnLine l : p.getLines()) {
            PurchaseReturnLineRecord lr = new PurchaseReturnLineRecord();
            lr.setPurchaseReturn(r);
            lr.setProductId(l.productId());
            lr.setProductName(l.productName());
            lr.setUnit(l.unit());
            lr.setQuantity(l.quantity());
            lr.setUnitCost(l.unitCost());
            lr.setAmount(l.amount());
            r.getLines().add(lr);
        }
        return toDomain(jpa.save(r));
    }

    @Override
    public List<PurchaseReturn> findAllNewestFirst() {
        return jpa.findAllByOrderByReturnDateDescIdDesc().stream().map(this::toDomain).toList();
    }

    @Override
    public List<PurchaseReturn> findByOrder(long orderId) {
        return jpa.findByOrderIdOrderByIdDesc(orderId).stream().map(this::toDomain).toList();
    }

    private PurchaseReturn toDomain(PurchaseReturnRecord r) {
        List<PurchaseReturnLine> lines = r.getLines().stream()
                .map(l -> new PurchaseReturnLine(l.getProductId(), l.getProductName(), l.getUnit(), l.getQuantity(),
                        l.getUnitCost(), l.getAmount()))
                .toList();
        return PurchaseReturn.restore(r.getId(), r.getNumber(), r.getOrderId(), r.getOrderNumber(), r.getSupplierId(),
                r.getSupplierName(), r.getReturnDate(), r.getReason(), lines, r.getCreatedBy());
    }
}
