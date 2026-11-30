package org.example.erp.modules.purchasing.application.contracts;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Host-supplied port: takes goods sent back to a supplier out of stock and returns the stock value removed, which is
 * the quantity at the product's current average cost (rounded to cents), not necessarily the purchase cost.
 */
public interface ReturnedStockIssuer {
    BigDecimal issue(long productId, BigDecimal quantity, String reference, LocalDate date);
}
