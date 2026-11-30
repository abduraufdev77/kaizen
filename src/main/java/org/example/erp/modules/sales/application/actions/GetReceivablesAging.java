package org.example.erp.modules.sales.application.actions;

import org.example.erp.modules.sales.application.dto.ReceivablesAgingRowDTO;
import org.example.erp.modules.sales.domain.Invoice;
import org.example.erp.modules.sales.domain.InvoiceRepository;
import org.example.erp.modules.sales.domain.Payment;
import org.example.erp.modules.sales.domain.PaymentRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Open balances as of today. Invoices only keep their current paid and credited amounts, so past dates cannot be
 * reported. Advances and overpayments are not matched to invoices and are shown as credit instead.
 */
public final class GetReceivablesAging {
    private static final int BUCKETS = 5;

    private final InvoiceRepository invoices;
    private final PaymentRepository payments;
    private final Clock clock;

    public GetReceivablesAging(InvoiceRepository invoices, PaymentRepository payments, Clock clock) {
        this.invoices = invoices;
        this.payments = payments;
        this.clock = clock;
    }

    public List<ReceivablesAgingRowDTO> handle() {
        LocalDate today = LocalDate.now(clock);
        Map<Long, CustomerTotals> customers = new HashMap<>();
        for (Invoice invoice : invoices.findAllNewestFirst()) {
            CustomerTotals totals = customers.computeIfAbsent(invoice.getCustomerId(),
                    id -> new CustomerTotals(id, invoice.getCustomerName()));
            totals.addOwed(ChronoUnit.DAYS.between(invoice.getDueDate(), today), invoice.outstanding());
            totals.addCredit(invoice.overpaid());
        }
        for (Payment payment : payments.findAllNewestFirst()) {
            if (payment.invoiceId() != null) continue;
            customers.computeIfAbsent(payment.customerId(), id -> new CustomerTotals(id, payment.customerName()))
                    .addCredit(payment.amount());
        }
        return customers.values().stream()
                .map(CustomerTotals::toRow)
                .filter(row -> row.total().signum() != 0 || row.credit().signum() != 0)
                .sorted(Comparator.comparing(ReceivablesAgingRowDTO::customer))
                .toList();
    }

    private static final class CustomerTotals {
        private final long id;
        private final String name;
        private final BigDecimal[] owed = new BigDecimal[BUCKETS];
        private BigDecimal credit = BigDecimal.ZERO.setScale(2);

        private CustomerTotals(long id, String name) {
            this.id = id;
            this.name = name;
            Arrays.fill(owed, BigDecimal.ZERO.setScale(2));
        }

        private void addOwed(long daysLate, BigDecimal amount) {
            int bucket = bucket(daysLate);
            owed[bucket] = owed[bucket].add(amount);
        }

        private void addCredit(BigDecimal amount) {
            credit = credit.add(amount);
        }

        private static int bucket(long daysLate) {
            if (daysLate <= 0) return 0;
            if (daysLate <= 30) return 1;
            if (daysLate <= 60) return 2;
            return daysLate <= 90 ? 3 : 4;
        }

        private ReceivablesAgingRowDTO toRow() {
            BigDecimal total = Arrays.stream(owed).reduce(BigDecimal.ZERO, BigDecimal::add);
            return new ReceivablesAgingRowDTO(id, name, owed[0], owed[1], owed[2], owed[3], owed[4], total, credit,
                    total.subtract(credit));
        }
    }
}
