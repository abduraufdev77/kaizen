package org.example.erp.modules.purchasing.domain;

import java.math.BigDecimal;

public record ReturnItem(long productId, BigDecimal quantity) {}
