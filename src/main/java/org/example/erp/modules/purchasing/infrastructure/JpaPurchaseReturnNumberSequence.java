package org.example.erp.modules.purchasing.infrastructure;

import org.example.erp.modules.purchasing.domain.PurchaseReturnNumberSequence;
import org.springframework.stereotype.Repository;

/** Must be called inside the returning transaction; the row lock serialises concurrent returns. */
@Repository
class JpaPurchaseReturnNumberSequence implements PurchaseReturnNumberSequence {
    private final PurchaseReturnCounterJpaRepository jpa;

    JpaPurchaseReturnNumberSequence(PurchaseReturnCounterJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public long next() {
        PurchaseReturnCounterRecord counter = jpa.findForUpdate().orElseGet(() -> {
            PurchaseReturnCounterRecord created = new PurchaseReturnCounterRecord();
            created.setId(1L);
            return jpa.saveAndFlush(created);
        });
        counter.setLastNumber(counter.getLastNumber() + 1);
        return jpa.save(counter).getLastNumber();
    }
}
