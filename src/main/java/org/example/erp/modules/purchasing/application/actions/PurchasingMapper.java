package org.example.erp.modules.purchasing.application.actions;

import org.example.erp.modules.purchasing.application.dto.PurchaseOrderDTO;
import org.example.erp.modules.purchasing.application.dto.PurchaseOrderLineDTO;
import org.example.erp.modules.purchasing.application.dto.PurchaseReturnDTO;
import org.example.erp.modules.purchasing.application.dto.PurchaseReturnLineDTO;
import org.example.erp.modules.purchasing.application.dto.SupplierPaymentDTO;
import org.example.erp.modules.purchasing.application.enums.OrderStatus;
import org.example.erp.modules.purchasing.application.enums.PaymentChannel;
import org.example.erp.modules.purchasing.application.enums.PaymentProgress;
import org.example.erp.modules.purchasing.domain.PurchaseOrder;
import org.example.erp.modules.purchasing.domain.PurchaseReturn;
import org.example.erp.modules.purchasing.domain.SupplierPayment;

final class PurchasingMapper {
    private PurchasingMapper() {}

    static PurchaseOrderDTO toDto(PurchaseOrder o) {
        return new PurchaseOrderDTO(o.getId(), o.getNumber(), o.getSupplierId(), o.getSupplierName(), o.getOrderDate(),
                OrderStatus.valueOf(o.getStatus().name()), o.getReceivedDate(), o.getTotal(), o.billed(), o.getPaid(),
                o.getReturned(), o.outstanding(), progress(o), o.getCreatedBy(),
                o.getLines().stream().map(l -> new PurchaseOrderLineDTO(l.productId(), l.productName(), l.unit(),
                        l.quantity(), l.unitCost(), l.lineTotal(), l.returnedQuantity(), l.returnable())).toList());
    }

    private static PaymentProgress progress(PurchaseOrder o) {
        if (o.billed().signum() == 0) return PaymentProgress.UNPAID;
        if (o.outstanding().signum() == 0) return o.isFullyReturned() ? PaymentProgress.RETURNED : PaymentProgress.PAID;
        return o.getPaid().signum() == 0 && o.getReturned().signum() == 0 ? PaymentProgress.UNPAID : PaymentProgress.PARTIAL;
    }

    static PurchaseReturnDTO toDto(PurchaseReturn r) {
        return new PurchaseReturnDTO(r.getId(), r.getNumber(), r.getOrderId(), r.getOrderNumber(), r.getSupplierId(),
                r.getSupplierName(), r.getDate(), r.getReason(), r.getTotal(), r.getCreatedBy(),
                r.getLines().stream().map(l -> new PurchaseReturnLineDTO(l.productId(), l.productName(), l.unit(),
                        l.quantity(), l.unitCost(), l.amount())).toList());
    }

    static SupplierPaymentDTO toDto(SupplierPayment p) {
        return new SupplierPaymentDTO(p.id(), p.supplierId(), p.supplierName(), p.orderId(), p.orderNumber(), p.date(),
                p.amount(), PaymentChannel.valueOf(p.method().name()), p.note(), p.createdBy());
    }
}
