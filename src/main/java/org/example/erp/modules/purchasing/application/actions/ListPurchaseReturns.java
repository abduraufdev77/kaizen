package org.example.erp.modules.purchasing.application.actions;

import org.example.erp.modules.purchasing.application.dto.PurchaseReturnDTO;
import org.example.erp.modules.purchasing.domain.PurchaseReturnRepository;

import java.util.List;

public final class ListPurchaseReturns {
    private final PurchaseReturnRepository returns;

    public ListPurchaseReturns(PurchaseReturnRepository returns) {
        this.returns = returns;
    }

    /** orderId is optional; without it every return is listed. */
    public List<PurchaseReturnDTO> handle(Long orderId) {
        var found = orderId == null ? returns.findAllNewestFirst() : returns.findByOrder(orderId);
        return found.stream().map(PurchasingMapper::toDto).toList();
    }
}
