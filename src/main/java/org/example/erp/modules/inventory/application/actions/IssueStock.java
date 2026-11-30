package org.example.erp.modules.inventory.application.actions;

import org.example.erp.modules.inventory.application.commands.IssueStockCommand;
import org.example.erp.modules.inventory.domain.MovementType;
import org.example.erp.modules.inventory.domain.Product;
import org.example.erp.modules.inventory.domain.ProductRepository;
import org.example.erp.modules.inventory.domain.StockMovement;
import org.example.erp.modules.inventory.domain.StockMovementRepository;
import org.example.erp.platform.NotFoundException;
import org.example.erp.platform.TransactionRunner;

import java.math.BigDecimal;

/** Takes goods out of stock for a sale or a return to the supplier and returns the unit cost they were valued at. */
public final class IssueStock {
    private record Movement(MovementType type, String reason) {}

    private final ProductRepository products;
    private final StockMovementRepository movements;
    private final TransactionRunner tx;

    public IssueStock(ProductRepository products, StockMovementRepository movements, TransactionRunner tx) {
        this.products = products;
        this.movements = movements;
        this.tx = tx;
    }

    public BigDecimal handle(IssueStockCommand c) {
        return tx.run(() -> {
            Product product = products.findById(c.productId()).orElseThrow(() -> new NotFoundException("Product not found"));
            BigDecimal unitCost = product.issue(c.quantity());
            Product saved = products.save(product);
            Movement movement = switch (c.purpose()) {
                case SALE -> new Movement(MovementType.SALE, "Sale");
                case PURCHASE_RETURN -> new Movement(MovementType.PURCHASE_RETURN, "Return to supplier");
            };
            movements.save(StockMovement.record(saved, c.date(), movement.type(), c.quantity().negate(), unitCost,
                    c.reference(), movement.reason()));
            return unitCost;
        });
    }
}
