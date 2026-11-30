package org.example.erp.modules.purchasing.domain;

import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Goods sent back to a supplier against one received order. Created only through {@link PurchaseOrder#returnGoods}. */
@Getter
public final class PurchaseReturn {
    private final Long id;
    private final String number;
    private final long orderId;
    private final String orderNumber;
    private final long supplierId;
    private final String supplierName;
    private final LocalDate date;
    private final String reason;
    private final List<PurchaseReturnLine> lines;
    private final BigDecimal total;
    private final String createdBy;

    private PurchaseReturn(Long id, String number, long orderId, String orderNumber, long supplierId, String supplierName,
                           LocalDate date, String reason, List<PurchaseReturnLine> lines, String createdBy) {
        this.id = id;
        this.number = number;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.date = date;
        this.reason = reason;
        this.lines = List.copyOf(lines);
        this.total = lines.stream().map(PurchaseReturnLine::amount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        this.createdBy = createdBy;
    }

    static PurchaseReturn issue(String number, PurchaseOrder order, LocalDate date, String reason,
                                List<PurchaseReturnLine> lines, String createdBy) {
        return new PurchaseReturn(null, number, order.getId(), order.getNumber(), order.getSupplierId(),
                order.getSupplierName(), date, reason, lines, createdBy);
    }

    public static PurchaseReturn restore(Long id, String number, long orderId, String orderNumber, long supplierId,
                                         String supplierName, LocalDate date, String reason, List<PurchaseReturnLine> lines,
                                         String createdBy) {
        return new PurchaseReturn(id, number, orderId, orderNumber, supplierId, supplierName, date, reason, lines, createdBy);
    }
}
