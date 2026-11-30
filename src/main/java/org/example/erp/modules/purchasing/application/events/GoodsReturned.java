package org.example.erp.modules.purchasing.application.events;

import org.example.erp.platform.BaseIntegrationEvent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * total is what the supplier credits us at the purchase cost; stockValue is the value the goods left stock at
 * (their average cost). The two differ when the product's average cost has moved since the purchase.
 */
public final class GoodsReturned extends BaseIntegrationEvent {
    private final String returnNumber;
    private final String orderNumber;
    private final long supplierId;
    private final String supplierName;
    private final LocalDate date;
    private final BigDecimal total;
    private final BigDecimal stockValue;

    public GoodsReturned(String returnNumber, String orderNumber, long supplierId, String supplierName, LocalDate date,
                         BigDecimal total, BigDecimal stockValue) {
        super(returnNumber, null);
        this.returnNumber = returnNumber;
        this.orderNumber = orderNumber;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.date = date;
        this.total = total;
        this.stockValue = stockValue;
    }

    public String returnNumber() {
        return returnNumber;
    }

    public String orderNumber() {
        return orderNumber;
    }

    public long supplierId() {
        return supplierId;
    }

    public String supplierName() {
        return supplierName;
    }

    public LocalDate date() {
        return date;
    }

    public BigDecimal total() {
        return total;
    }

    public BigDecimal stockValue() {
        return stockValue;
    }

    @Override
    public String eventName() {
        return "purchasing.goods-returned";
    }

    @Override
    public Map<String, Object> payload() {
        return Map.of("returnNumber", returnNumber, "orderNumber", orderNumber, "supplierId", supplierId,
                "supplierName", supplierName, "date", date.toString(), "total", total.toPlainString(),
                "stockValue", stockValue.toPlainString());
    }
}
