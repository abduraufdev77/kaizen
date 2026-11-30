package org.example.erp.modules.purchasing.infrastructure;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "purchasing_return_counter")
@Getter @Setter
class PurchaseReturnCounterRecord {
    @Id
    private Long id;
    private long lastNumber;
}
