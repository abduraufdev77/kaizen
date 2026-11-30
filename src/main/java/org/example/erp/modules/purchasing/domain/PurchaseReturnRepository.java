package org.example.erp.modules.purchasing.domain;

import java.util.List;

public interface PurchaseReturnRepository {
    PurchaseReturn save(PurchaseReturn purchaseReturn);

    List<PurchaseReturn> findAllNewestFirst();

    List<PurchaseReturn> findByOrder(long orderId);
}
