package org.example.erp.modules.purchasing.domain;

import java.math.BigDecimal;

/** amount is what the supplier credits us for this line at the purchase cost, already rounded to cents. */
public record PurchaseReturnLine(long productId, String productName, String unit, BigDecimal quantity, BigDecimal unitCost,
                                 BigDecimal amount) {}
