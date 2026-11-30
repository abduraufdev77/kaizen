package org.example.erp.modules.purchasing.application.actions;

import org.example.erp.modules.purchasing.application.commands.ReturnGoodsCommand;
import org.example.erp.modules.purchasing.application.contracts.ReturnedStockIssuer;
import org.example.erp.modules.purchasing.application.dto.PurchaseReturnDTO;
import org.example.erp.modules.purchasing.application.events.GoodsReturned;
import org.example.erp.modules.purchasing.domain.PurchaseOrder;
import org.example.erp.modules.purchasing.domain.PurchaseOrderRepository;
import org.example.erp.modules.purchasing.domain.PurchaseReturn;
import org.example.erp.modules.purchasing.domain.PurchaseReturnLine;
import org.example.erp.modules.purchasing.domain.PurchaseReturnNumberSequence;
import org.example.erp.modules.purchasing.domain.PurchaseReturnRepository;
import org.example.erp.modules.purchasing.domain.ReturnItem;
import org.example.erp.platform.CurrentActor;
import org.example.erp.platform.IntegrationEventPublisher;
import org.example.erp.platform.NotFoundException;
import org.example.erp.platform.TransactionRunner;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;

/** Purchase return: sends received goods back, takes them out of stock and reduces what we owe the supplier. */
public final class ReturnGoodsToSupplier {
    private final PurchaseOrderRepository orders;
    private final PurchaseReturnRepository returns;
    private final PurchaseReturnNumberSequence numbers;
    private final ReturnedStockIssuer stock;
    private final IntegrationEventPublisher events;
    private final TransactionRunner tx;
    private final CurrentActor actor;
    private final Clock clock;

    public ReturnGoodsToSupplier(PurchaseOrderRepository orders, PurchaseReturnRepository returns,
                                 PurchaseReturnNumberSequence numbers, ReturnedStockIssuer stock,
                                 IntegrationEventPublisher events, TransactionRunner tx, CurrentActor actor, Clock clock) {
        this.orders = orders;
        this.returns = returns;
        this.numbers = numbers;
        this.stock = stock;
        this.events = events;
        this.tx = tx;
        this.actor = actor;
        this.clock = clock;
    }

    public PurchaseReturnDTO handle(ReturnGoodsCommand c) {
        LocalDate date = c.date() == null ? LocalDate.now(clock) : c.date();
        String reason = c.reason() == null || c.reason().isBlank() ? null : c.reason().trim();
        var items = c.items().stream()
                .map(i -> new ReturnItem(i.productId(), i.quantity().setScale(3, RoundingMode.HALF_UP))).toList();
        return tx.run(() -> {
            PurchaseOrder order = orders.findById(c.orderId()).orElseThrow(() -> new NotFoundException("Purchase order not found"));
            String number = String.format("DN-%05d", numbers.next());
            PurchaseReturn purchaseReturn = order.returnGoods(number, date, reason, items, actor.username());
            orders.save(order);
            PurchaseReturn saved = returns.save(purchaseReturn);
            BigDecimal stockValue = BigDecimal.ZERO.setScale(2);
            for (PurchaseReturnLine line : saved.getLines()) {
                stockValue = stockValue.add(stock.issue(line.productId(), line.quantity(), saved.getNumber(), date));
            }
            events.publish(new GoodsReturned(saved.getNumber(), saved.getOrderNumber(), saved.getSupplierId(),
                    saved.getSupplierName(), date, saved.getTotal(), stockValue));
            return PurchasingMapper.toDto(saved);
        });
    }
}
