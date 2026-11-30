package org.example.erp.modules.purchasing.application.dto;

import org.example.erp.modules.purchasing.application.enums.OrderStatus;
import org.example.erp.modules.purchasing.application.enums.PaymentProgress;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** billed is the total once received (zero before); returned is the value sent back; outstanding = billed - paid - returned. */
public record PurchaseOrderDTO(long id, String number, long supplierId, String supplierName, LocalDate orderDate,
                               OrderStatus status, LocalDate receivedDate, BigDecimal total, BigDecimal billed,
                               BigDecimal paid, BigDecimal returned, BigDecimal outstanding, PaymentProgress paymentStatus,
                               String createdBy, List<PurchaseOrderLineDTO> lines) {}
