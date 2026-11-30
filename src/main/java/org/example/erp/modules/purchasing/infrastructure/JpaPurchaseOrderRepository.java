package org.example.erp.modules.purchasing.infrastructure;

import org.example.erp.modules.purchasing.domain.PurchaseOrder;
import org.example.erp.modules.purchasing.domain.PurchaseOrderLine;
import org.example.erp.modules.purchasing.domain.PurchaseOrderRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
class JpaPurchaseOrderRepository implements PurchaseOrderRepository {
    private final PurchaseOrderJpaRepository jpa;

    JpaPurchaseOrderRepository(PurchaseOrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<PurchaseOrder> findById(long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<PurchaseOrder> findAllNewestFirst() {
        return jpa.findAllByOrderByOrderDateDescIdDesc().stream().map(this::toDomain).toList();
    }

    @Override
    public PurchaseOrder save(PurchaseOrder o) {
        // order lines are fixed at creation apart from how much has been returned; lines keep their id order
        PurchaseOrderRecord r = o.getId() == null ? new PurchaseOrderRecord() : jpa.getReferenceById(o.getId());
        r.setNumber(o.getNumber());
        r.setSupplierId(o.getSupplierId());
        r.setSupplierName(o.getSupplierName());
        r.setOrderDate(o.getOrderDate());
        r.setStatus(o.getStatus());
        r.setReceivedDate(o.getReceivedDate());
        r.setPaid(o.getPaid());
        r.setReturned(o.getReturned());
        r.setCreatedBy(o.getCreatedBy());
        if (o.getId() == null) {
            for (PurchaseOrderLine l : o.getLines()) {
                PurchaseOrderLineRecord lr = new PurchaseOrderLineRecord();
                lr.setOrder(r);
                lr.setProductId(l.productId());
                lr.setProductName(l.productName());
                lr.setUnit(l.unit());
                lr.setQuantity(l.quantity());
                lr.setUnitCost(l.unitCost());
                lr.setReturnedQuantity(l.returnedQuantity());
                r.getLines().add(lr);
            }
        } else {
            for (int n = 0; n < o.getLines().size(); n++) {
                r.getLines().get(n).setReturnedQuantity(o.getLines().get(n).returnedQuantity());
            }
        }
        return toDomain(jpa.save(r));
    }

    private PurchaseOrder toDomain(PurchaseOrderRecord r) {
        List<PurchaseOrderLine> lines = r.getLines().stream()
                .map(l -> new PurchaseOrderLine(l.getProductId(), l.getProductName(), l.getUnit(), l.getQuantity(), l.getUnitCost(),
                        orZero(l.getReturnedQuantity(), 3)))
                .toList();
        return PurchaseOrder.restore(r.getId(), r.getNumber(), r.getSupplierId(), r.getSupplierName(), r.getOrderDate(), lines,
                r.getStatus(), r.getReceivedDate(), r.getPaid(), orZero(r.getReturned(), 2), r.getCreatedBy());
    }

    /** Columns added after the first release are null on older rows. */
    private static BigDecimal orZero(BigDecimal value, int scale) {
        return value == null ? BigDecimal.ZERO.setScale(scale) : value;
    }
}
