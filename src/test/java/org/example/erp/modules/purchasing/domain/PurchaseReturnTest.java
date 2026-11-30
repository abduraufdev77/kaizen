package org.example.erp.modules.purchasing.domain;

import org.example.erp.platform.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PurchaseReturnTest {
    private static final LocalDate ORDERED = LocalDate.of(2026, 10, 20);
    private static final LocalDate RECEIVED = ORDERED.plusDays(2);

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    private static PurchaseOrder received(PurchaseOrderLine... lines) {
        return PurchaseOrder.restore(1L, "PO-00001", 7, "Grain Co", ORDERED, List.of(lines), PurchaseOrderStatus.RECEIVED,
                RECEIVED, n("0.00"), n("0.00"), "manager");
    }

    private static PurchaseOrderLine flour(String quantity, String unitCost) {
        return new PurchaseOrderLine(1, "Flour", "KG", n(quantity), n(unitCost));
    }

    @Test
    void returningGoodsCreditsThePurchaseCostAndReducesWhatIsOwed() {
        PurchaseOrder order = received(flour("100", "2000"));

        PurchaseReturn ret = order.returnGoods("DN-00001", RECEIVED, "Damaged bags", List.of(new ReturnItem(1, n("30"))), "manager");

        assertEquals("PO-00001", ret.getOrderNumber());
        assertEquals(7, ret.getSupplierId());
        assertEquals("Damaged bags", ret.getReason());
        assertEquals(0, n("60000").compareTo(ret.getTotal()));
        assertEquals(0, n("60000").compareTo(order.getReturned()));
        assertEquals(0, n("140000").compareTo(order.outstanding()));
        assertEquals(0, n("70").compareTo(order.getLines().getFirst().returnable()));
        assertFalse(order.isFullyReturned());
    }

    @Test
    void returningALineInSeveralStepsCreditsExactlyTheLineTotal() {
        PurchaseOrder order = received(flour("10", "0.3333"));
        assertEquals(0, n("3.33").compareTo(order.getTotal()));

        BigDecimal credited = BigDecimal.ZERO;
        for (String qty : List.of("3", "3", "4")) {
            credited = credited.add(order.returnGoods("DN", RECEIVED, null, List.of(new ReturnItem(1, n(qty))), "m").getTotal());
        }

        assertEquals(0, n("3.33").compareTo(credited));
        assertEquals(0, BigDecimal.ZERO.compareTo(order.outstanding()));
        assertTrue(order.isFullyReturned());
    }

    @Test
    void aProductOnSeveralLinesIsReturnedFromTheFirstLineWithQuantityLeft() {
        PurchaseOrder order = received(flour("10", "1000"), flour("10", "1200"));

        PurchaseReturn ret = order.returnGoods("DN-00001", RECEIVED, null, List.of(new ReturnItem(1, n("15"))), "m");

        assertEquals(2, ret.getLines().size());
        assertEquals(0, n("10").compareTo(ret.getLines().get(0).quantity()));
        assertEquals(0, n("5").compareTo(ret.getLines().get(1).quantity()));
        assertEquals(0, n("16000").compareTo(ret.getTotal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(order.getLines().get(0).returnable()));
        assertEquals(0, n("5").compareTo(order.getLines().get(1).returnable()));
    }

    @Test
    void returnsBeyondWhatWasPaidLeaveNothingOutstanding() {
        PurchaseOrder order = received(flour("10", "1000"));
        order.applyPayment(n("8000"));

        order.returnGoods("DN-00001", RECEIVED, null, List.of(new ReturnItem(1, n("5"))), "m");

        assertEquals(0, BigDecimal.ZERO.compareTo(order.outstanding()), "the supplier now owes us 3,000");
        assertThrows(BusinessRuleException.class, () -> order.applyPayment(n("0.01")));
    }

    @Test
    void onlyReceivedQuantitiesOfProductsOnTheOrderCanBeReturned() {
        PurchaseOrder order = received(flour("10", "1000"));
        order.returnGoods("DN-00001", RECEIVED, null, List.of(new ReturnItem(1, n("4"))), "m");

        assertThrows(BusinessRuleException.class,
                () -> order.returnGoods("DN-00002", RECEIVED, null, List.of(new ReturnItem(1, n("6.001"))), "m"));
        assertThrows(BusinessRuleException.class,
                () -> order.returnGoods("DN-00002", RECEIVED, null, List.of(new ReturnItem(2, n("1"))), "m"));
        assertThrows(BusinessRuleException.class,
                () -> order.returnGoods("DN-00002", RECEIVED, null, List.of(new ReturnItem(1, n("0"))), "m"));
        assertThrows(BusinessRuleException.class, () -> order.returnGoods("DN-00002", RECEIVED, null, List.of(), "m"));
        assertThrows(BusinessRuleException.class,
                () -> order.returnGoods("DN-00002", RECEIVED.minusDays(1), null, List.of(new ReturnItem(1, n("1"))), "m"));

        assertEquals(0, n("6").compareTo(order.getLines().getFirst().returnable()), "rejected returns change nothing");
        assertEquals(0, n("4000").compareTo(order.getReturned()));
    }

    @Test
    void goodsCannotBeReturnedBeforeTheOrderIsReceived() {
        PurchaseOrder order = PurchaseOrder.create("PO-00002", 7, "Grain Co", ORDERED, List.of(flour("10", "1000")), "m");
        assertThrows(BusinessRuleException.class,
                () -> order.returnGoods("DN-00001", ORDERED, null, List.of(new ReturnItem(1, n("1"))), "m"));

        order.confirm();
        assertThrows(BusinessRuleException.class,
                () -> order.returnGoods("DN-00001", ORDERED, null, List.of(new ReturnItem(1, n("1"))), "m"));
    }
}
