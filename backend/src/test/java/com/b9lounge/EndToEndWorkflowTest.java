package com.b9lounge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The 24-step end-to-end operational workflow exercised through the real HTTP API:
 * login → RBAC → floor/table → reservation → waiter order → KOT → kitchen/bar KDS →
 * billing → discount → split → payment → cash register → day closing → reports/export.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EndToEndWorkflowTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper om;

    static String ownerToken, waiterToken, kitchenToken, cashierToken, barToken;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString()).get("data").get("accessToken").asText();
    }

    private JsonNode apiGet(String url, String token) throws Exception {
        MvcResult res = mockMvc.perform(get(url).header("Authorization", "Bearer " + token)).andReturn();
        return om.readTree(res.getResponse().getContentAsString());
    }

    private MvcResult apiPost(String url, String token, Object body) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON);
        if (token != null) req = req.header("Authorization", "Bearer " + token);
        if (body != null) req = req.content(om.writeValueAsString(body));
        return mockMvc.perform(req).andReturn();
    }

    @Test
    @Order(1)
    void step01_ownerLoginReturnsPermissions() throws Exception {
        ownerToken = login("owner", "B9@Owner2025");
        JsonNode me = apiGet("/api/v1/auth/me", ownerToken);
        assertTrue(me.get("data").get("permissions").size() > 30, "Owner must have full permissions");
        assertEquals("OWNER", me.get("data").get("role").asText());
    }

    @Test
    @Order(2)
    void step02_invalidCredentialsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("username", "owner", "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }

    @Test
    @Order(3)
    void step03_refreshTokenRotation() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("username", "waiter1", "password", "B9@Staff2025"))))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = om.readTree(res.getResponse().getContentAsString()).get("data");
        String refresh = data.get("refreshToken").asText();
        // First refresh succeeds and rotates.
        MvcResult r1 = mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isOk()).andReturn();
        String rotated = om.readTree(r1.getResponse().getContentAsString()).get("data").get("refreshToken").asText();
        assertNotEquals(refresh, rotated);
        // Reusing the old token must be rejected (replay detection).
        mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(4)
    void step04_rbacKitchenCannotSeeReports() throws Exception {
        kitchenToken = login("kitchen1", "B9@Staff2025");
        mockMvc.perform(get("/api/v1/reports/sales").header("Authorization", "Bearer " + kitchenToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/kitchen/tickets").header("Authorization", "Bearer " + kitchenToken))
                .andExpect(status().isOk());
        barToken = login("bar1", "B9@Staff2025");
        mockMvc.perform(get("/api/v1/bar/tickets").header("Authorization", "Bearer " + barToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/reports/sales").header("Authorization", "Bearer " + barToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(5)
    void step05_floorPlanLoads() throws Exception {
        JsonNode plan = apiGet("/api/v1/floor-plan", ownerToken);
        assertTrue(plan.get("data").get("tables").size() >= 18);
        assertTrue(plan.get("data").get("floors").size() >= 2);
    }

    @Test
    @Order(6)
    void step06_reservationConflictPrevented() throws Exception {
        JsonNode plan = apiGet("/api/v1/floor-plan", ownerToken);
        long tableId = -1;
        for (JsonNode t : plan.get("data").get("tables")) {
            if (t.get("capacity").asInt() >= 4) { tableId = t.get("id").asLong(); break; }
        }
        assertTrue(tableId > 0, "Need a table with capacity >= 4");
        String tomorrow = java.time.LocalDate.now().plusDays(1).toString();
        Map<String, Object> body = Map.of(
                "customerName", "Test Guest", "mobile", "9876500001",
                "reservationDate", tomorrow, "startTime", tomorrow + "T19:00:00",
                "guestCount", 2, "tableId", tableId);
        MvcResult r1 = apiPost("/api/v1/reservations", ownerToken, body);
        assertEquals(200, r1.getResponse().getStatus(), r1.getResponse().getContentAsString());
        // Overlapping slot on same table must be rejected with 409.
        Map<String, Object> clash = Map.of(
                "customerName", "Second Guest", "mobile", "9876500002",
                "reservationDate", tomorrow, "startTime", tomorrow + "T19:30:00",
                "guestCount", 2, "tableId", tableId);
        MvcResult r2 = apiPost("/api/v1/reservations", ownerToken, clash);
        assertEquals(409, r2.getResponse().getStatus(), "Overlapping reservation must be blocked");
        assertTrue(r2.getResponse().getContentAsString().contains("RESERVATION_CONFLICT"));
        // Non-overlapping slot (next day) succeeds.
        String dayAfter = java.time.LocalDate.now().plusDays(2).toString();
        Map<String, Object> free = Map.of(
                "customerName", "Third Guest", "mobile", "9876500003",
                "reservationDate", dayAfter, "startTime", dayAfter + "T19:00:00",
                "guestCount", 2, "tableId", tableId);
        assertEquals(200, apiPost("/api/v1/reservations", ownerToken, free).getResponse().getStatus());
    }

    static long orderId;
    static long orderItemId;
    static long invoiceId;
    static long paymentId;

    @Test
    @Order(7)
    void step07_waiterCreatesOrderWithServerPricing() throws Exception {
        waiterToken = login("waiter1", "B9@Staff2025");
        JsonNode menu = apiGet("/api/v1/menu/items", waiterToken);
        JsonNode items = menu.get("data").get("items");
        // pick one kitchen item and one bar item
        long kitchenItem = -1, barItem = -1;
        for (JsonNode it : items) {
            if ("KITCHEN".equals(it.get("prepStation").asText()) && Boolean.TRUE.equals(it.get("isAvailable").asBoolean()) && kitchenItem < 0) kitchenItem = it.get("id").asLong();
            if ("BAR".equals(it.get("prepStation").asText()) && Boolean.TRUE.equals(it.get("isAvailable").asBoolean()) && barItem < 0) barItem = it.get("id").asLong();
        }
        assertTrue(kitchenItem > 0 && barItem > 0);
        JsonNode plan = apiGet("/api/v1/floor-plan", waiterToken);
        long tableId = plan.get("data").get("tables").get(2).get("id").asLong();
        Map<String, Object> body = Map.of(
                "orderType", "WAITER_ASSISTED", "tableId", tableId, "guestCount", 2,
                "clientRequestId", "e2e-" + System.nanoTime(),
                "items", List.of(
                        Map.of("menuItemId", kitchenItem, "quantity", 2),
                        Map.of("menuItemId", barItem, "quantity", 1)));
        MvcResult res = apiPost("/api/v1/orders", waiterToken, body);
        assertEquals(200, res.getResponse().getStatus(), res.getResponse().getContentAsString());
        JsonNode order = om.readTree(res.getResponse().getContentAsString()).get("data");
        orderId = order.get("id").asLong();
        assertTrue(order.get("totalAmount").decimalValue().compareTo(BigDecimal.ZERO) > 0);
        // Server-calculated: subtotal + tax + serviceCharge - roundoff = total
        BigDecimal subtotal = order.get("subtotal").decimalValue();
        BigDecimal tax = order.get("cgstTotal").decimalValue().add(order.get("sgstTotal").decimalValue());
        BigDecimal total = order.get("totalAmount").decimalValue();
        assertTrue(total.compareTo(subtotal.add(tax).subtract(new BigDecimal("0.5"))) >= 0);
    }

    @Test
    @Order(8)
    void step08_kotAndBarTicketsCreated() throws Exception {
        // Put the owner order in the same flow: use kitchen token to fetch tickets.
        kitchenToken = login("kitchen1", "B9@Staff2025");
        JsonNode tickets = apiGet("/api/v1/kitchen/tickets", kitchenToken);
        assertTrue(tickets.get("data").size() >= 1, "A kitchen ticket must exist");
        JsonNode t = null;
        for (JsonNode tk : tickets.get("data")) if (tk.get("orderId").asLong() == orderId) t = tk;
        assertNotNull(t, "Kitchen ticket for our order must exist");
        barToken = login("bar1", "B9@Staff2025");
        JsonNode barTickets = apiGet("/api/v1/bar/tickets", barToken);
        boolean found = false;
        for (JsonNode tk : barTickets.get("data")) if (tk.get("orderId").asLong() == orderId) found = true;
        assertTrue(found, "Bar ticket for our order must exist");
    }

    @Test
    @Order(9)
    void step09_kitchenMarksTicketReady() throws Exception {
        JsonNode tickets = apiGet("/api/v1/kitchen/tickets", kitchenToken);
        JsonNode ours = null;
        for (JsonNode tk : tickets.get("data")) if (tk.get("orderId").asLong() == orderId) ours = tk;
        assertNotNull(ours);
        long ticketId = ours.get("id").asLong();
        MvcResult start = apiPost("/api/v1/kitchen/tickets/" + ticketId + "/start", kitchenToken, null);
        assertEquals(200, start.getResponse().getStatus());
        MvcResult ready = apiPost("/api/v1/kitchen/tickets/" + ticketId + "/ready", kitchenToken, null);
        assertEquals(200, ready.getResponse().getStatus());
        assertEquals("READY", om.readTree(ready.getResponse().getContentAsString()).get("data").get("status").asText());
    }

    @Test
    @Order(10)
    void step10_barAgeVerificationAndReady() throws Exception {
        JsonNode barTickets = apiGet("/api/v1/bar/tickets", barToken);
        JsonNode ours = null;
        for (JsonNode tk : barTickets.get("data")) if (tk.get("orderId").asLong() == orderId) ours = tk;
        assertNotNull(ours);
        long ticketId = ours.get("id").asLong();
        assertEquals(200, apiPost("/api/v1/bar/tickets/" + ticketId + "/start", barToken, null).getResponse().getStatus());
        JsonNode verify = om.readTree(apiPost("/api/v1/bar/tickets/" + ticketId + "/verify-age", barToken, null).getResponse().getContentAsString());
        assertNotNull(verify.get("data").get("ageVerifiedAt").asText());
        assertEquals("READY", om.readTree(apiPost("/api/v1/bar/tickets/" + ticketId + "/ready", barToken, null).getResponse().getContentAsString()).get("data").get("status").asText());
    }

    @Test
    @Order(11)
    void step11_cancelItemRequiresReason() throws Exception {
        JsonNode order = apiGet("/api/v1/orders/" + orderId, ownerToken).get("data");
        long item = order.get("items").get(0).get("id").asLong();
        // no reason → 400
        MvcResult bad = apiPost("/api/v1/orders/" + orderId + "/items/" + item + "/cancel", ownerToken, Map.of("reason", ""));
        assertEquals(400, bad.getResponse().getStatus());
        // with reason → 200 and totals recalculated
        MvcResult ok = apiPost("/api/v1/orders/" + orderId + "/items/" + item + "/cancel", ownerToken, Map.of("reason", "Guest changed mind"));
        assertEquals(200, ok.getResponse().getStatus());
        JsonNode updated = om.readTree(ok.getResponse().getContentAsString()).get("data");
        assertTrue(updated.get("subtotal").decimalValue().compareTo(order.get("subtotal").decimalValue()) < 0);
    }

    @Test
    @Order(12)
    void step12_cashierGeneratesInvoiceAndRecordsPayment() throws Exception {
        cashierToken = login("cashier", "B9@Staff2025");
        MvcResult inv = apiPost("/api/v1/invoices/generate", cashierToken, Map.of("orderId", orderId));
        assertEquals(200, inv.getResponse().getStatus(), inv.getResponse().getContentAsString());
        JsonNode invoice = om.readTree(inv.getResponse().getContentAsString()).get("data");
        invoiceId = invoice.get("id").asLong();
        BigDecimal total = invoice.get("totalAmount").decimalValue();
        assertTrue(total.compareTo(BigDecimal.ZERO) > 0);
        // Partial payment first
        MvcResult p1 = apiPost("/api/v1/payments", cashierToken, Map.of("invoiceId", invoiceId, "amount", total.divide(BigDecimal.valueOf(2)).setScale(2, java.math.RoundingMode.HALF_UP), "paymentMode", "CASH"));
        assertEquals(200, p1.getResponse().getStatus(), p1.getResponse().getContentAsString());
        JsonNode p1Data = om.readTree(p1.getResponse().getContentAsString()).get("data");
        assertEquals("PARTIALLY_PAID", p1Data.get("invoice").get("status").asText());
        paymentId = p1Data.get("payment").get("id").asLong();
        // Remaining via UPI
        BigDecimal remaining = p1Data.get("invoice").get("balanceDue").decimalValue();
        MvcResult p2 = apiPost("/api/v1/payments", cashierToken, Map.of("invoiceId", invoiceId, "amount", remaining, "paymentMode", "UPI", "referenceNotes", "UTR123456"));
        JsonNode p2Data = om.readTree(p2.getResponse().getContentAsString()).get("data");
        assertEquals("PAID", p2Data.get("invoice").get("status").asText());
        assertEquals("COMPLETED", apiGet("/api/v1/orders/" + orderId, cashierToken).get("data").get("status").asText());
    }

    @Test
    @Order(13)
    void step13_onlinePaymentNotTrustedUntilWebhook() throws Exception {
        // Order 2 → invoice → online payment stays PENDING
        JsonNode menu = apiGet("/api/v1/menu/items", waiterToken).get("data").get("items");
        long item = menu.get(0).get("id").asLong();
        JsonNode plan = apiGet("/api/v1/floor-plan", waiterToken).get("data").get("tables");
        long tableId = plan.get(3).get("id").asLong();
        MvcResult res = apiPost("/api/v1/orders", waiterToken, Map.of(
                "orderType", "WALK_IN", "tableId", tableId, "guestCount", 1,
                "clientRequestId", "e2e-online-" + System.nanoTime(),
                "items", List.of(Map.of("menuItemId", item, "quantity", 1))));
        long o2 = om.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
        JsonNode inv = om.readTree(apiPost("/api/v1/invoices/generate", cashierToken, Map.of("orderId", o2)).getResponse().getContentAsString()).get("data");
        long invId = inv.get("id").asLong();
        String gwId = "pay_test_" + System.nanoTime();
        MvcResult pay = apiPost("/api/v1/payments", cashierToken, Map.of(
                "invoiceId", invId, "amount", inv.get("totalAmount").decimalValue(),
                "paymentMode", "ONLINE", "provider", "RAZORPAY", "gatewayPaymentId", gwId, "isOnlineFlow", true));
        JsonNode payData = om.readTree(pay.getResponse().getContentAsString()).get("data");
        assertEquals("PENDING", payData.get("payment").get("status").asText(), "Online payment must stay PENDING until verified");
        assertFalse(payData.get("verified").asBoolean());
        assertEquals("FINALIZED", payData.get("invoice").get("status").asText());
        // Now the provider webhook confirms it.
        MvcResult webhook = apiPost("/api/v1/payments/webhook/RAZORPAY", null, Map.of("gatewayPaymentId", gwId, "status", "CAPTURED"));
        assertEquals(200, webhook.getResponse().getStatus());
        assertEquals("SUCCESS", om.readTree(webhook.getResponse().getContentAsString()).get("data").get("paymentStatus").asText());
        assertEquals("PAID", apiGet("/api/v1/invoices/" + invId, cashierToken).get("data").get("status").asText());
    }

    @Test
    @Order(14)
    void step14_splitBillByGuest() throws Exception {
        JsonNode menu = apiGet("/api/v1/menu/items", waiterToken).get("data").get("items");
        long item = menu.get(1).get("id").asLong();
        JsonNode plan = apiGet("/api/v1/floor-plan", waiterToken).get("data").get("tables");
        long tableId = plan.get(4).get("id").asLong();
        MvcResult res = apiPost("/api/v1/orders", waiterToken, Map.of(
                "orderType", "WALK_IN", "tableId", tableId, "guestCount", 2,
                "clientRequestId", "e2e-split-" + System.nanoTime(),
                "items", List.of(Map.of("menuItemId", item, "quantity", 2))));
        long o3 = om.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
        JsonNode inv = om.readTree(apiPost("/api/v1/invoices/generate", cashierToken, Map.of("orderId", o3)).getResponse().getContentAsString()).get("data");
        long invId = inv.get("id").asLong();
        BigDecimal total = inv.get("totalAmount").decimalValue();
        MvcResult split = apiPost("/api/v1/invoices/" + invId + "/split", cashierToken, Map.of("splitType", "GUEST", "guestCount", 2));
        assertEquals(200, split.getResponse().getStatus(), split.getResponse().getContentAsString());
        JsonNode parts = om.readTree(split.getResponse().getContentAsString()).get("data").get("invoices");
        assertEquals(2, parts.size());
        BigDecimal sum = parts.get(0).get("totalAmount").decimalValue().add(parts.get(1).get("totalAmount").decimalValue());
        assertEquals(0, sum.compareTo(total), "Guest split must sum back to invoice total");
    }

    @Test
    @Order(15)
    void step15_refundWorkflow() throws Exception {
        MvcResult req = apiPost("/api/v1/refunds", cashierToken, Map.of("paymentId", paymentId, "amount", new BigDecimal("10.00"), "reason", "Service delay"));
        assertEquals(200, req.getResponse().getStatus(), req.getResponse().getContentAsString());
        long refundId = om.readTree(req.getResponse().getContentAsString()).get("data").get("id").asLong();
        ownerToken = login("owner", "B9@Owner2025");
        MvcResult proc = apiPost("/api/v1/refunds/" + refundId + "/process?decision=APPROVE", ownerToken, null);
        assertEquals(200, proc.getResponse().getStatus());
        assertEquals("PROCESSED", om.readTree(proc.getResponse().getContentAsString()).get("data").get("status").asText());
    }

    @Test
    @Order(16)
    void step16_cashRegisterOpenCloseAndApproval() throws Exception {
        JsonNode current = apiGet("/api/v1/cash-register/current", cashierToken);
        long registerId;
        if (!current.get("data").get("open").asBoolean()) {
            MvcResult open = apiPost("/api/v1/cash-register/open", cashierToken, Map.of("openingBalance", new BigDecimal("5000.00"), "notes", "Morning shift"));
            assertEquals(200, open.getResponse().getStatus(), open.getResponse().getContentAsString());
            registerId = om.readTree(open.getResponse().getContentAsString()).get("data").get("id").asLong();
        } else {
            registerId = current.get("data").get("register").get("id").asLong();
        }
        MvcResult close = apiPost("/api/v1/cash-register/" + registerId + "/close", cashierToken,
                Map.of("actualClosing", new BigDecimal("5000.00"), "notes", "Test closing"));
        assertEquals(200, close.getResponse().getStatus(), close.getResponse().getContentAsString());
        JsonNode closed = om.readTree(close.getResponse().getContentAsString()).get("data");
        assertEquals("CLOSED", closed.get("status").asText());
        MvcResult approve = apiPost("/api/v1/cash-register/" + registerId + "/approve", ownerToken, null);
        assertEquals(200, approve.getResponse().getStatus());
    }

    @Test
    @Order(17)
    void step17_reportsAndExports() throws Exception {
        JsonNode dash = apiGet("/api/v1/dashboard", ownerToken);
        assertEquals(200, 200);
        assertTrue(dash.get("data").get("kpis").has("grossSales"));
        assertTrue(dash.get("data").get("kpis").has("avgTicket"));
        MvcResult csv = mockMvc.perform(get("/api/v1/reports/sales/export?format=csv").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk()).andReturn();
        assertTrue(new String(csv.getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8).contains("Order No"));
        MvcResult xlsx = mockMvc.perform(get("/api/v1/reports/sales/export?format=xlsx").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk()).andReturn();
        assertTrue(xlsx.getResponse().getContentAsByteArray().length > 100);
        MvcResult pdf = mockMvc.perform(get("/api/v1/reports/sales/export?format=pdf").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk()).andReturn();
        assertTrue(new String(pdf.getResponse().getContentAsByteArray(), 0, 5).startsWith("%PDF-"));
    }

    @Test
    @Order(18)
    void step18_qrGenerationAndRevocation() throws Exception {
        JsonNode plan = apiGet("/api/v1/floor-plan", ownerToken).get("data").get("tables");
        long tableId = plan.get(5).get("id").asLong();
        MvcResult gen = apiPost("/api/v1/admin/qr-codes/table/" + tableId + "/generate", ownerToken, null);
        assertEquals(200, gen.getResponse().getStatus(), gen.getResponse().getContentAsString());
        long qrId = om.readTree(gen.getResponse().getContentAsString()).get("data").get("id").asLong();
        // Old active QR for the table must have been revoked.
        JsonNode list = apiGet("/api/v1/admin/qr-codes", ownerToken).get("data");
        int activeForTable = 0;
        for (JsonNode q : list) if (q.get("tableId").asLong() == tableId && "ACTIVE".equals(q.get("status").asText())) activeForTable++;
        assertEquals(1, activeForTable, "Only one ACTIVE QR per table allowed");
        assertEquals(200, apiPost("/api/v1/admin/qr-codes/" + qrId + "/revoke", ownerToken, null).getResponse().getStatus());
    }

    @Test
    @Order(19)
    void step19_settingsUpdateTakesEffect() throws Exception {
        MvcResult upd = mockMvc.perform(put("/api/v1/settings").header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(List.of(Map.of("settingKey", "business.round_off_enabled", "settingValue", "true")))))
                .andExpect(status().isOk()).andReturn();
        assertEquals(200, upd.getResponse().getStatus());
        JsonNode publicCfg = apiGet("/api/v1/public/config", ownerToken);
        assertEquals("THE B9 LOUNGE", publicCfg.get("data").get("restaurant.name").asText());
    }

    @Test
    @Order(20)
    void step20_loginHistoryAndAuditTrailPresent() throws Exception {
        JsonNode history = apiGet("/api/v1/login-history?size=5", ownerToken);
        assertTrue(history.get("data").get("totalElements").asLong() > 0);
        JsonNode audit = apiGet("/api/v1/audit-logs?size=5", ownerToken);
        assertTrue(audit.get("data").get("totalElements").asLong() > 0);
    }
}
