package org.example.erp.modules.sales.application.dto;

import java.math.BigDecimal;

/**
 * What one customer owes, split by days past the due date. credit is money we hold that is not matched to an invoice;
 * net = total - credit.
 */
public record ReceivablesAgingRowDTO(long customerId, String customer, BigDecimal notDue, BigDecimal days1To30,
                                     BigDecimal days31To60, BigDecimal days61To90, BigDecimal over90, BigDecimal total,
                                     BigDecimal credit, BigDecimal net) {}
