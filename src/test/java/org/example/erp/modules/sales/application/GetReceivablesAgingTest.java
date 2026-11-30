package org.example.erp.modules.sales.application;

import org.example.erp.modules.sales.application.actions.GetReceivablesAging;
import org.example.erp.modules.sales.application.dto.ReceivablesAgingRowDTO;
import org.example.erp.modules.sales.domain.Invoice;
import org.example.erp.modules.sales.domain.InvoiceLine;
import org.example.erp.modules.sales.domain.InvoiceRepository;
import org.example.erp.modules.sales.domain.Payment;
import org.example.erp.modules.sales.domain.PaymentMethod;
import org.example.erp.modules.sales.domain.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GetReceivablesAgingTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);
    private static final long SILK_ROAD = 5;
    private static final long MARKET = 6;

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    private static Invoice invoice(long customerId, String customer, LocalDate due, String total, String paid, String credited) {
        return Invoice.restore(1L, "INV-00001", customerId, customer, due.minusDays(10), due,
                List.of(new InvoiceLine(1, "Flour", "KG", n("1.000"), n(total), n("1.0000"))), n(paid), n(credited), "accountant");
    }

    private static Payment payment(long customerId, String customer, Long invoiceId, String amount) {
        return new Payment(1L, customerId, customer, invoiceId, invoiceId == null ? null : "INV-00001", TODAY, n(amount),
                PaymentMethod.CASH, null, "accountant");
    }

    private static List<ReceivablesAgingRowDTO> report(List<Invoice> invoices, List<Payment> payments) {
        return new GetReceivablesAging(new InMemoryInvoices(invoices), new InMemoryPayments(payments),
                Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)).handle();
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, n(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    @ParameterizedTest(name = "{0} days after the due date")
    @CsvSource({
            "-5, 100, 0, 0, 0, 0",
            "0,  100, 0, 0, 0, 0",
            "1,  0, 100, 0, 0, 0",
            "30, 0, 100, 0, 0, 0",
            "31, 0, 0, 100, 0, 0",
            "60, 0, 0, 100, 0, 0",
            "61, 0, 0, 0, 100, 0",
            "90, 0, 0, 0, 100, 0",
            "91, 0, 0, 0, 0, 100"})
    void placesWhatIsOwedByDaysPastTheDueDate(int daysLate, String notDue, String to30, String to60, String to90, String over90) {
        ReceivablesAgingRowDTO row = report(
                List.of(invoice(SILK_ROAD, "Silk Road", TODAY.minusDays(daysLate), "100.00", "0.00", "0.00")), List.of()).getFirst();

        assertAmount(notDue, row.notDue());
        assertAmount(to30, row.days1To30());
        assertAmount(to60, row.days31To60());
        assertAmount(to90, row.days61To90());
        assertAmount(over90, row.over90());
        assertAmount("100", row.total());
    }

    @Test
    void countsOnlyWhatIsLeftAfterPaymentsAndReturns() {
        ReceivablesAgingRowDTO row = report(
                List.of(invoice(SILK_ROAD, "Silk Road", TODAY.minusDays(5), "100.00", "30.00", "20.00")), List.of()).getFirst();

        assertAmount("50", row.days1To30());
        assertAmount("50", row.total());
        assertAmount("0", row.credit());
    }

    @Test
    void addsUpEachCustomerSeparatelyInNameOrder() {
        List<ReceivablesAgingRowDTO> rows = report(List.of(
                invoice(SILK_ROAD, "Silk Road", TODAY, "132.00", "0.00", "0.00"),
                invoice(MARKET, "Market", TODAY.minusDays(1), "10.00", "0.00", "0.00"),
                invoice(SILK_ROAD, "Silk Road", TODAY.minusDays(45), "40.00", "0.00", "0.00")), List.of());

        assertEquals(List.of("Market", "Silk Road"), rows.stream().map(ReceivablesAgingRowDTO::customer).toList());
        assertAmount("132", rows.getLast().notDue());
        assertAmount("40", rows.getLast().days31To60());
        assertAmount("172", rows.getLast().total());
    }

    @Test
    void keepsOneRowUnderTheNewestNameWhenACustomerIsRenamed() {
        List<ReceivablesAgingRowDTO> rows = report(List.of(
                invoice(SILK_ROAD, "Silk Road LLC", TODAY, "10.00", "0.00", "0.00"),
                invoice(SILK_ROAD, "Silk Road", TODAY, "20.00", "0.00", "0.00")), List.of());

        assertEquals(List.of("Silk Road LLC"), rows.stream().map(ReceivablesAgingRowDTO::customer).toList());
        assertAmount("30", rows.getFirst().total());
    }

    @Test
    void leavesOutCustomersWhoOweNothingAndHaveNoCredit() {
        assertEquals(List.of(), report(
                List.of(invoice(MARKET, "Market", TODAY.minusDays(50), "100.00", "100.00", "0.00")),
                List.of(payment(MARKET, "Market", 1L, "100.00"))));
    }

    @Test
    void showsAdvancesAsCreditWithoutReducingTheInvoices() {
        ReceivablesAgingRowDTO row = report(
                List.of(invoice(SILK_ROAD, "Silk Road", TODAY.minusDays(45), "172.00", "0.00", "0.00")),
                List.of(payment(SILK_ROAD, "Silk Road", null, "20.00"))).getFirst();

        assertAmount("172", row.days31To60());
        assertAmount("172", row.total());
        assertAmount("20", row.credit());
        assertAmount("152", row.net());
    }

    @Test
    void paymentsAgainstAnInvoiceAreNotCountedAgainAsCredit() {
        ReceivablesAgingRowDTO row = report(
                List.of(invoice(SILK_ROAD, "Silk Road", TODAY, "100.00", "30.00", "0.00")),
                List.of(payment(SILK_ROAD, "Silk Road", 1L, "30.00"))).getFirst();

        assertAmount("0", row.credit());
        assertAmount("70", row.net());
    }

    @Test
    void goodsReturnedAfterPaymentLeaveCredit() {
        ReceivablesAgingRowDTO row = report(
                List.of(invoice(SILK_ROAD, "Silk Road", TODAY.minusDays(5), "100.00", "100.00", "25.00")), List.of()).getFirst();

        assertAmount("0", row.total());
        assertAmount("25", row.credit());
        assertAmount("-25", row.net());
    }

    @Test
    void listsACustomerWhoHasOnlyPaidAnAdvance() {
        ReceivablesAgingRowDTO row = report(List.of(), List.of(payment(MARKET, "Market", null, "15.00"))).getFirst();

        assertEquals("Market", row.customer());
        assertAmount("-15", row.net());
    }

    private record InMemoryInvoices(List<Invoice> invoices) implements InvoiceRepository {
        @Override
        public Optional<Invoice> findById(long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Invoice> findAllNewestFirst() {
            return invoices;
        }

        @Override
        public Invoice save(Invoice invoice) {
            throw new UnsupportedOperationException();
        }
    }

    private record InMemoryPayments(List<Payment> payments) implements PaymentRepository {
        @Override
        public Payment save(Payment payment) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Payment> findAllNewestFirst() {
            return payments;
        }
    }
}
