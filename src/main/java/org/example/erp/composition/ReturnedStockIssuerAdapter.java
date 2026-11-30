package org.example.erp.composition;

import org.example.erp.modules.inventory.application.actions.IssueStock;
import org.example.erp.modules.inventory.application.commands.IssueStockCommand;
import org.example.erp.modules.inventory.application.enums.StockIssue;
import org.example.erp.modules.purchasing.application.contracts.ReturnedStockIssuer;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Component
class ReturnedStockIssuerAdapter implements ReturnedStockIssuer {
    private final IssueStock issueStock;

    ReturnedStockIssuerAdapter(IssueStock issueStock) {
        this.issueStock = issueStock;
    }

    @Override
    public BigDecimal issue(long productId, BigDecimal quantity, String reference, LocalDate date) {
        BigDecimal unitCost = issueStock.handle(new IssueStockCommand(productId, quantity, StockIssue.PURCHASE_RETURN, reference, date));
        return quantity.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
    }
}
