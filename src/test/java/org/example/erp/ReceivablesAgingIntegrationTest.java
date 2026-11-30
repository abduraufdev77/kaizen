package org.example.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.erp.modules.accounting.application.actions.GetPartnerBalance;
import org.example.erp.modules.accounting.application.enums.LedgerRole;
import org.example.erp.modules.inventory.application.actions.AdjustStock;
import org.example.erp.modules.inventory.application.actions.CreateProduct;
import org.example.erp.modules.inventory.application.commands.AdjustStockCommand;
import org.example.erp.modules.inventory.application.commands.SaveProductCommand;
import org.example.erp.modules.inventory.application.enums.UnitOfMeasure;
import org.example.erp.modules.partners.application.actions.CreatePartner;
import org.example.erp.modules.partners.application.commands.SavePartnerCommand;
import org.example.erp.modules.partners.application.enums.PartnerKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** SAL-9: invoices have a due date, and the aging report agrees with the customer's balance in the ledger. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:aging;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@WithMockUser(username = "accountant", roles = "ACCOUNTANT")
class ReceivablesAgingIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired CreatePartner createPartner;
    @Autowired CreateProduct createProduct;
    @Autowired AdjustStock adjustStock;
    @Autowired GetPartnerBalance partnerBalance;

    private final LocalDate today = LocalDate.now();
    private long customerId;
    private long productId;

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    @BeforeEach
    void customerAndStock() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        customerId = createPartner.handle(new SavePartnerCommand("Silk Road " + unique, PartnerKind.CUSTOMER, null, null, null, null, null, true)).id();
        productId = createProduct.handle(new SaveProductCommand("F-" + unique, "Flour", UnitOfMeasure.KG, n("2200"), true, null)).id();
        adjustStock.handle(new AdjustStockCommand(productId, n("500"), n("2000"), "Opening stock"));
    }

    private Map<String, Object> invoice(LocalDate date, LocalDate dueDate, int quantity) {
        Map<String, Object> body = new HashMap<>();
        body.put("customerId", customerId);
        body.put("date", date);
        body.put("dueDate", dueDate);
        body.put("items", List.of(Map.of("productId", productId, "quantity", quantity)));
        return body;
    }

    private JsonNode send(String url, Map<String, Object> body) throws Exception {
        return json.readTree(mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private void pay(Long invoiceId, int amount) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("customerId", customerId);
        body.put("invoiceId", invoiceId);
        body.put("amount", amount);
        body.put("method", "CASH");
        send("/api/sales/payments", body);
    }

    private JsonNode agingRow() throws Exception {
        JsonNode rows = json.readTree(mvc.perform(get("/api/sales/receivables-aging")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        for (JsonNode row : rows) if (row.get("customerId").asLong() == customerId) return row;
        throw new AssertionError("No aging row for the customer");
    }

    private static void assertAmount(String expected, JsonNode row, String field) {
        assertEquals(0, n(expected).compareTo(row.get(field).decimalValue()), field + " was " + row.get(field));
    }

    @Test
    void theDueDateIsStoredAndSurvivesAPayment() throws Exception {
        long id = send("/api/sales/invoices", invoice(today, today.plusDays(7), 10)).get("id").asLong();
        pay(id, 1000);

        mvc.perform(get("/api/sales/invoices/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(1000))
                .andExpect(jsonPath("$.dueDate").value(today.plusDays(7).toString()));
    }

    @Test
    void withoutADueDateTheInvoiceIsDueInThirtyDays() throws Exception {
        assertEquals(today.plusDays(30).toString(), send("/api/sales/invoices", invoice(today, null, 1)).path("dueDate").asText());
    }

    @Test
    void aDueDateBeforeTheInvoiceDateIsRejected() throws Exception {
        mvc.perform(post("/api/sales/invoices").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(invoice(today, today.minusDays(1), 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("An invoice cannot be due before its date"));
    }

    @Test
    void invoicesFromBeforeDueDatesExistedAgeFromTheDefault() throws Exception {
        long id = send("/api/sales/invoices", invoice(today.minusDays(40), today, 1)).get("id").asLong();
        jdbc.update("update sales_invoices set due_date = null where id = ?", id);

        mvc.perform(get("/api/sales/invoices/" + id))
                .andExpect(jsonPath("$.dueDate").value(today.minusDays(10).toString()));
        assertAmount("2200", agingRow(), "days1To30");
    }

    @Test
    void theNetAmountMatchesTheLedgerAfterPaymentsReturnsAndAdvances() throws Exception {
        long late = send("/api/sales/invoices", invoice(today.minusDays(60), today.minusDays(45), 20)).get("id").asLong();
        send("/api/sales/invoices", invoice(today, null, 60));
        long settled = send("/api/sales/invoices", invoice(today, null, 5)).get("id").asLong();
        pay(late, 4000);
        pay(settled, 11000);
        send("/api/sales/invoices/" + settled + "/credit-notes", Map.of("items", List.of(Map.of("productId", productId, "quantity", 2))));
        pay(null, 20000);

        JsonNode row = agingRow();

        assertAmount("132000", row, "notDue");
        assertAmount("40000", row, "days31To60");
        assertAmount("172000", row, "total");
        assertAmount("24400", row, "credit");
        assertAmount("147600", row, "net");
        assertEquals(0, partnerBalance.handle(customerId, LedgerRole.RECEIVABLE).compareTo(row.get("net").decimalValue()),
                "net must equal the ledger balance");
    }
}
