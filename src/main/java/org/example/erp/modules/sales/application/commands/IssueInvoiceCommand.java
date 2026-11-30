package org.example.erp.modules.sales.application.commands;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * date, dueDate and an item's unitPrice are optional: today, the default payment term and the product's sale price
 * are used when absent.
 */
public record IssueInvoiceCommand(long customerId, LocalDate date, LocalDate dueDate, List<Item> items) {
    public IssueInvoiceCommand(long customerId, LocalDate date, List<Item> items) {
        this(customerId, date, null, items);
    }

    public record Item(long productId, BigDecimal quantity, BigDecimal unitPrice) {}
}
