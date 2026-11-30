package org.example.erp.modules.purchasing.domain;

import lombok.Getter;
import org.example.erp.platform.BusinessRuleException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * DRAFT -> CONFIRMED -> RECEIVED, or CANCELLED from DRAFT or CONFIRMED. Receiving takes in the full ordered quantity
 * and makes the order total payable to the supplier; only then can payments be applied to it and goods be returned.
 * returned is the value of goods sent back to the supplier. It settles the order like a payment; whatever paid plus
 * returned exceeds the total is credit we hold with the supplier.
 */
@Getter
public final class PurchaseOrder {
    private final Long id;
    private final String number;
    private final long supplierId;
    private final String supplierName;
    private final LocalDate orderDate;
    private List<PurchaseOrderLine> lines;
    private final BigDecimal total;
    private PurchaseOrderStatus status;
    private LocalDate receivedDate;
    private BigDecimal paid;
    private BigDecimal returned;
    private final String createdBy;

    private PurchaseOrder(Long id, String number, long supplierId, String supplierName, LocalDate orderDate,
                          List<PurchaseOrderLine> lines, PurchaseOrderStatus status, LocalDate receivedDate,
                          BigDecimal paid, BigDecimal returned, String createdBy) {
        this.id = id;
        this.number = number;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.orderDate = orderDate;
        this.lines = List.copyOf(lines);
        this.total = lines.stream().map(PurchaseOrderLine::lineTotal).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        this.status = status;
        this.receivedDate = receivedDate;
        this.paid = paid;
        this.returned = returned;
        this.createdBy = createdBy;
    }

    public static PurchaseOrder create(String number, long supplierId, String supplierName, LocalDate orderDate,
                                       List<PurchaseOrderLine> lines, String createdBy) {
        if (lines.isEmpty()) throw new BusinessRuleException("Add at least one item");
        PurchaseOrder order = new PurchaseOrder(null, number, supplierId, supplierName, orderDate, lines,
                PurchaseOrderStatus.DRAFT, null, BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), createdBy);
        if (order.total.signum() <= 0) throw new BusinessRuleException("Order total must be greater than zero");
        return order;
    }

    public static PurchaseOrder restore(Long id, String number, long supplierId, String supplierName, LocalDate orderDate,
                                        List<PurchaseOrderLine> lines, PurchaseOrderStatus status, LocalDate receivedDate,
                                        BigDecimal paid, BigDecimal returned, String createdBy) {
        return new PurchaseOrder(id, number, supplierId, supplierName, orderDate, lines, status, receivedDate, paid,
                returned, createdBy);
    }

    public void confirm() {
        if (status != PurchaseOrderStatus.DRAFT) throw new BusinessRuleException("Only a draft order can be confirmed; " + number + " is " + status);
        this.status = PurchaseOrderStatus.CONFIRMED;
    }

    public void receive(LocalDate date) {
        if (status != PurchaseOrderStatus.CONFIRMED)
            throw new BusinessRuleException("Only a confirmed order can be received; " + number + " is " + status);
        if (date.isBefore(orderDate)) throw new BusinessRuleException("Goods cannot be received before the order date");
        this.status = PurchaseOrderStatus.RECEIVED;
        this.receivedDate = date;
    }

    public void cancel() {
        if (status != PurchaseOrderStatus.DRAFT && status != PurchaseOrderStatus.CONFIRMED)
            throw new BusinessRuleException("Only a draft or confirmed order can be cancelled; " + number + " is " + status);
        this.status = PurchaseOrderStatus.CANCELLED;
    }

    /** What the supplier has billed us: the order total once the goods are received. */
    public BigDecimal billed() {
        return status == PurchaseOrderStatus.RECEIVED ? total : BigDecimal.ZERO.setScale(2);
    }

    public BigDecimal outstanding() {
        return billed().subtract(paid).subtract(returned).max(BigDecimal.ZERO.setScale(2));
    }

    public boolean isFullyReturned() {
        return lines.stream().allMatch(l -> l.returnable().signum() == 0);
    }

    public void applyPayment(BigDecimal amount) {
        if (status != PurchaseOrderStatus.RECEIVED)
            throw new BusinessRuleException("Only received orders can be paid; record an advance without an order instead");
        if (amount.compareTo(outstanding()) > 0)
            throw new BusinessRuleException("Payment exceeds the outstanding amount of " + outstanding());
        this.paid = paid.add(amount);
    }

    /**
     * Sends received goods back at the cost they were bought at. A product ordered on several lines is returned from
     * the first line that still has quantity left. Each line's amount is the difference of rounded running totals, so
     * returning everything in several steps credits exactly the line total.
     */
    public PurchaseReturn returnGoods(String returnNumber, LocalDate date, String reason, List<ReturnItem> items, String createdBy) {
        if (status != PurchaseOrderStatus.RECEIVED)
            throw new BusinessRuleException("Only received goods can be returned; " + number + " is " + status);
        if (items.isEmpty()) throw new BusinessRuleException("Add at least one item to return");
        if (date.isBefore(receivedDate)) throw new BusinessRuleException("A return cannot be dated before the goods were received");
        List<PurchaseOrderLine> updated = new ArrayList<>(lines);
        List<PurchaseReturnLine> returnLines = new ArrayList<>();
        for (ReturnItem item : items) {
            if (item.quantity().signum() <= 0) throw new BusinessRuleException("Return quantity must be greater than zero");
            List<Integer> matching = new ArrayList<>();
            for (int i = 0; i < updated.size(); i++) if (updated.get(i).productId() == item.productId()) matching.add(i);
            if (matching.isEmpty()) throw new BusinessRuleException("Product " + item.productId() + " is not on order " + number);
            BigDecimal available = matching.stream().map(i -> updated.get(i).returnable()).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (item.quantity().compareTo(available) > 0)
                throw new BusinessRuleException("Cannot return " + item.quantity() + " of " + updated.get(matching.getFirst()).productName()
                        + ": only " + available + " left to return on " + number);

            BigDecimal left = item.quantity();
            for (int i : matching) {
                if (left.signum() == 0) break;
                PurchaseOrderLine line = updated.get(i);
                BigDecimal take = left.min(line.returnable());
                if (take.signum() == 0) continue;
                BigDecimal before = line.returnedQuantity();
                BigDecimal after = before.add(take);
                returnLines.add(new PurchaseReturnLine(line.productId(), line.productName(), line.unit(), take,
                        line.unitCost(), line.amountOf(after).subtract(line.amountOf(before))));
                updated.set(i, line.withReturned(after));
                left = left.subtract(take);
            }
        }
        PurchaseReturn purchaseReturn = PurchaseReturn.issue(returnNumber, this, date, reason, returnLines, createdBy);
        this.lines = List.copyOf(updated);
        this.returned = returned.add(purchaseReturn.getTotal());
        return purchaseReturn;
    }
}
