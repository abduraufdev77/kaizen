package org.example.erp;

import org.example.erp.modules.accounting.application.actions.ClosePeriod;
import org.example.erp.modules.accounting.application.actions.GetPartnerBalance;
import org.example.erp.modules.accounting.application.actions.GetTrialBalance;
import org.example.erp.modules.accounting.application.actions.ReopenPeriod;
import org.example.erp.modules.accounting.application.dto.TrialBalanceDTO;
import org.example.erp.modules.accounting.application.enums.LedgerRole;
import org.example.erp.modules.inventory.application.actions.CreateProduct;
import org.example.erp.modules.inventory.application.actions.FindProduct;
import org.example.erp.modules.inventory.application.actions.ListStockMovements;
import org.example.erp.modules.inventory.application.commands.SaveProductCommand;
import org.example.erp.modules.inventory.application.enums.MovementKind;
import org.example.erp.modules.inventory.application.enums.UnitOfMeasure;
import org.example.erp.modules.partners.application.actions.CreatePartner;
import org.example.erp.modules.partners.application.commands.SavePartnerCommand;
import org.example.erp.modules.partners.application.enums.PartnerKind;
import org.example.erp.modules.purchasing.application.actions.*;
import org.example.erp.modules.purchasing.application.commands.CreatePurchaseOrderCommand;
import org.example.erp.modules.purchasing.application.commands.RecordSupplierPaymentCommand;
import org.example.erp.modules.purchasing.application.commands.ReturnGoodsCommand;
import org.example.erp.modules.purchasing.application.dto.PurchaseOrderDTO;
import org.example.erp.modules.purchasing.application.dto.PurchaseReturnDTO;
import org.example.erp.modules.purchasing.application.enums.PaymentChannel;
import org.example.erp.modules.purchasing.application.enums.PaymentProgress;
import org.example.erp.platform.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PUR-6: goods sent back to the supplier leave stock and reduce what we owe, with the ledger kept balanced. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:purchasereturns;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@WithMockUser(username = "manager", roles = "MANAGER")
class PurchaseReturnsIntegrationTest {
    @Autowired CreatePartner createPartner;
    @Autowired CreateProduct createProduct;
    @Autowired FindProduct findProduct;
    @Autowired ListStockMovements listMovements;
    @Autowired CreatePurchaseOrder createOrder;
    @Autowired ConfirmPurchaseOrder confirmOrder;
    @Autowired ReceivePurchaseOrder receiveOrder;
    @Autowired FindPurchaseOrder findOrder;
    @Autowired RecordSupplierPayment recordPayment;
    @Autowired ReturnGoodsToSupplier returnGoods;
    @Autowired ListPurchaseReturns listReturns;
    @Autowired GetTrialBalance trialBalance;
    @Autowired GetPartnerBalance partnerBalance;
    @Autowired ClosePeriod closePeriod;
    @Autowired ReopenPeriod reopenPeriod;
    @Autowired MockMvc mvc;

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    private BigDecimal balanceOf(TrialBalanceDTO tb, String code) {
        return tb.rows().stream().filter(r -> r.code().equals(code)).findFirst()
                .map(r -> r.debit().subtract(r.credit())).orElse(BigDecimal.ZERO);
    }

    private long supplier(String name) {
        return createPartner.handle(new SavePartnerCommand(name, PartnerKind.SUPPLIER, null, null, null, null, null, true)).id();
    }

    private long product(String code, String name) {
        return createProduct.handle(new SaveProductCommand(code, name, UnitOfMeasure.KG, n("3000"), true, null)).id();
    }

    private PurchaseOrderDTO receivedOrder(long supplierId, long productId, String quantity, String unitCost, LocalDate date) {
        PurchaseOrderDTO order = createOrder.handle(new CreatePurchaseOrderCommand(supplierId, date,
                List.of(new CreatePurchaseOrderCommand.Item(productId, n(quantity), n(unitCost)))));
        confirmOrder.handle(order.id());
        return receiveOrder.handle(order.id(), date);
    }

    private ReturnGoodsCommand returnOf(long orderId, long productId, String quantity, LocalDate date) {
        return new ReturnGoodsCommand(orderId, date, "Damaged", List.of(new ReturnGoodsCommand.Item(productId, n(quantity))));
    }

    @Test
    void aReturnTakesGoodsOutAtAverageCostAndCreditsTheSupplierAtPurchaseCost() {
        long grainCo = supplier("Return Grain Co");
        long flour = product("RT-FLOUR", "Flour");
        PurchaseOrderDTO first = receivedOrder(grainCo, flour, "100", "2000", null);
        receivedOrder(grainCo, flour, "100", "2400", null);
        assertEquals(0, n("2200").compareTo(findProduct.handle(flour).averageCost()));
        TrialBalanceDTO before = trialBalance.handle();

        PurchaseReturnDTO ret = returnGoods.handle(returnOf(first.id(), flour, "50", null));

        assertTrue(ret.number().matches("DN-\\d{5}"));
        assertEquals(first.number(), ret.orderNumber());
        assertEquals(0, n("100000").compareTo(ret.total()));

        var stock = findProduct.handle(flour);
        assertEquals(0, n("150").compareTo(stock.quantity()));
        assertEquals(0, n("2200").compareTo(stock.averageCost()), "issuing stock does not change the average cost");
        var movement = listMovements.handle(flour).getFirst();
        assertEquals(MovementKind.PURCHASE_RETURN, movement.type());
        assertEquals(ret.number(), movement.reference());
        assertEquals(0, n("-50").compareTo(movement.quantity()));

        PurchaseOrderDTO order = findOrder.handle(first.id());
        assertEquals(0, n("100000").compareTo(order.returned()));
        assertEquals(0, n("100000").compareTo(order.outstanding()));
        assertEquals(PaymentProgress.UNPAID, order.paymentStatus(), "a return is not a payment");
        assertEquals(0, n("50").compareTo(order.lines().getFirst().returnable()));

        TrialBalanceDTO after = trialBalance.handle();
        assertEquals(0, after.totalDebit().compareTo(after.totalCredit()), "ledger must stay balanced");
        assertEquals(0, n("100000").compareTo(balanceOf(after, "2000").subtract(balanceOf(before, "2000"))));
        assertEquals(0, n("-110000").compareTo(balanceOf(after, "1300").subtract(balanceOf(before, "1300"))));
        assertEquals(0, n("10000").compareTo(balanceOf(after, "5200").subtract(balanceOf(before, "5200"))),
                "stock left at 2,200/kg but the supplier credits only 2,000/kg");
        assertEquals(0, n("-340000").compareTo(partnerBalance.handle(grainCo, LedgerRole.PAYABLE)));

        recordPayment.handle(new RecordSupplierPaymentCommand(grainCo, first.id(), n("30000"), PaymentChannel.BANK, null, null));
        assertEquals(PaymentProgress.PARTIAL, findOrder.handle(first.id()).paymentStatus());
        recordPayment.handle(new RecordSupplierPaymentCommand(grainCo, first.id(), n("70000"), PaymentChannel.BANK, null, null));
        assertEquals(PaymentProgress.PAID, findOrder.handle(first.id()).paymentStatus(), "paid plus returned settles the order");
    }

    @Test
    void returningAPaidOrderInFullLeavesTheSupplierOwingUs() {
        long oilCo = supplier("Return Oil Co");
        long oil = product("RT-OIL", "Oil");
        PurchaseOrderDTO order = receivedOrder(oilCo, oil, "10", "1000", null);
        recordPayment.handle(new RecordSupplierPaymentCommand(oilCo, order.id(), n("10000"), PaymentChannel.CASH, null, null));

        returnGoods.handle(returnOf(order.id(), oil, "10", null));

        PurchaseOrderDTO reloaded = findOrder.handle(order.id());
        assertEquals(PaymentProgress.RETURNED, reloaded.paymentStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(reloaded.outstanding()));
        assertEquals(0, n("10000").compareTo(partnerBalance.handle(oilCo, LedgerRole.PAYABLE)), "debit balance: the supplier owes us");
        assertEquals(0, BigDecimal.ZERO.compareTo(findProduct.handle(oil).quantity()));
        assertThrows(BusinessRuleException.class, () -> returnGoods.handle(returnOf(order.id(), oil, "0.001", null)));
    }

    @Test
    void aReturnIsRejectedWithoutATraceWhenStockIsShortOrThePeriodIsClosed() {
        LocalDate today = LocalDate.now();
        long saltCo = supplier("Return Salt Co");
        long salt = product("RT-SALT", "Salt");
        PurchaseOrderDTO order = receivedOrder(saltCo, salt, "20", "500", today.minusDays(20));
        int returnsBefore = listReturns.handle(null).size();

        closePeriod.handle(today.minusDays(10));
        try {
            assertThrows(BusinessRuleException.class, () -> returnGoods.handle(returnOf(order.id(), salt, "5", today.minusDays(15))));
        } finally {
            reopenPeriod.handle(null);
        }

        assertEquals(returnsBefore, listReturns.handle(null).size(), "the return rolls back with its ledger entry");
        assertEquals(0, n("20").compareTo(findProduct.handle(salt).quantity()), "stock is not issued either");
        assertEquals(0, n("20").compareTo(findOrder.handle(order.id()).lines().getFirst().returnable()));
        assertEquals(0, n("10000").compareTo(findOrder.handle(order.id()).outstanding()));
    }

    @Test
    void returnsAreRecordedAndListedOverHttp() throws Exception {
        long sugarCo = supplier("Return Sugar Co");
        long sugar = product("RT-SUGAR", "Sugar");
        PurchaseOrderDTO order = receivedOrder(sugarCo, sugar, "8", "9000", null);

        mvc.perform(post("/api/purchase/orders/{id}/returns", order.id()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Wet\",\"items\":[{\"productId\":%d,\"quantity\":3}]}".formatted(sugar)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber").value(order.number()))
                .andExpect(jsonPath("$.reason").value("Wet"))
                .andExpect(jsonPath("$.total").value(27000.0))
                .andExpect(jsonPath("$.lines[0].quantity").value(3.0));
        mvc.perform(post("/api/purchase/orders/{id}/returns", order.id()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/purchase/returns").param("orderId", String.valueOf(order.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].supplierName").value("Return Sugar Co"));
        mvc.perform(get("/api/purchase/orders/{id}", order.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returned").value(27000.0))
                .andExpect(jsonPath("$.lines[0].returnable").value(5.0));
    }
}
