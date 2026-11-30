package org.example.erp.modules.purchasing.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PurchaseReturnDTO(long id, String number, long orderId, String orderNumber, long supplierId,
                                String supplierName, LocalDate date, String reason, BigDecimal total, String createdBy,
                                List<PurchaseReturnLineDTO> lines) {}
