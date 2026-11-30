package org.example.erp.modules.sales.domain;

import org.example.erp.platform.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InvoiceDueDateTest {
    private static final LocalDate SOLD = LocalDate.of(2026, 10, 20);
    private static final List<InvoiceLine> LINES = List.of(
            new InvoiceLine(1, "Flour", "KG", new BigDecimal("3.000"), new BigDecimal("10.00"), new BigDecimal("7.0000")));

    private static Invoice issue(LocalDate dueDate) {
        return Invoice.issue("INV-00001", 5, "Market", SOLD, dueDate, LINES, "accountant");
    }

    @Test
    void isDueThirtyDaysAfterTheInvoiceDateByDefault() {
        assertEquals(LocalDate.of(2026, 11, 19), issue(null).getDueDate());
    }

    @Test
    void keepsTheDueDateItWasIssuedWith() {
        assertEquals(LocalDate.of(2026, 10, 27), issue(LocalDate.of(2026, 10, 27)).getDueDate());
    }

    @Test
    void canBeDueOnTheInvoiceDate() {
        assertEquals(SOLD, issue(SOLD).getDueDate());
    }

    @Test
    void cannotBeDueBeforeTheInvoiceDate() {
        assertThrows(BusinessRuleException.class, () -> issue(SOLD.minusDays(1)));
    }

    @Test
    void anInvoiceStoredWithoutADueDateGetsTheDefault() {
        Invoice stored = Invoice.restore(1L, "INV-00001", 5, "Market", SOLD, null, LINES,
                new BigDecimal("0.00"), new BigDecimal("0.00"), "accountant");

        assertEquals(LocalDate.of(2026, 11, 19), stored.getDueDate());
    }
}
