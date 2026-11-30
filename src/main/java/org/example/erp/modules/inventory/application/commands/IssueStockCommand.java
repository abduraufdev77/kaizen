package org.example.erp.modules.inventory.application.commands;

import org.example.erp.modules.inventory.application.enums.StockIssue;

import java.math.BigDecimal;
import java.time.LocalDate;

public record IssueStockCommand(long productId, BigDecimal quantity, StockIssue purpose, String reference, LocalDate date) {}
