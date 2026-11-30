package org.example.erp.modules.purchasing.domain;

import org.example.erp.platform.BusinessRuleException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** returnedQuantity is how much of this line has been sent back to the supplier. */
public record PurchaseOrderLine(long productId, String productName, String unit, BigDecimal quantity, BigDecimal unitCost,
                                BigDecimal returnedQuantity) {

    public PurchaseOrderLine {
        if (quantity.signum() <= 0) throw new BusinessRuleException("Quantity must be greater than zero");
        if (unitCost.signum() < 0) throw new BusinessRuleException("Unit cost cannot be negative");
        if (returnedQuantity.signum() < 0 || returnedQuantity.compareTo(quantity) > 0)
            throw new BusinessRuleException("Returned quantity must be between zero and the ordered quantity");
    }

    public PurchaseOrderLine(long productId, String productName, String unit, BigDecimal quantity, BigDecimal unitCost) {
        this(productId, productName, unit, quantity, unitCost, BigDecimal.ZERO.setScale(3));
    }

    public BigDecimal lineTotal() {
        return amountOf(quantity);
    }

    public BigDecimal returnable() {
        return quantity.subtract(returnedQuantity);
    }

    BigDecimal amountOf(BigDecimal qty) {
        return qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
    }

    PurchaseOrderLine withReturned(BigDecimal returned) {
        return new PurchaseOrderLine(productId, productName, unit, quantity, unitCost, returned);
    }
}
