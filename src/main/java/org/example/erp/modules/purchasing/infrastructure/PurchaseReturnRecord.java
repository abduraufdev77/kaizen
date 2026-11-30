package org.example.erp.modules.purchasing.infrastructure;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchasing_returns")
@Getter @Setter
class PurchaseReturnRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true, nullable = false)
    private String number;
    private long orderId;
    private String orderNumber;
    private long supplierId;
    private String supplierName;
    private LocalDate returnDate;
    private String reason;
    private String createdBy;

    @OneToMany(mappedBy = "purchaseReturn", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @OrderBy("id")
    private List<PurchaseReturnLineRecord> lines = new ArrayList<>();
}
