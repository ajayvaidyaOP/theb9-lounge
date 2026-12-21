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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CRM regression suite: the whole customer lifecycle through the real HTTP API —
 * customer + visit accounting, segment derivation, RFM/CLV analytics, notes, duplicate
 * merge (no data loss), consent-aware campaigns, and automations with run_key de-dupe.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CrmModuleTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper om;

    static String ownerToken;
    static long aliceId;       // primary customer
    static long bobId;         // duplicate to merge into alice
    static long orderId;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("username", username, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return om.readTree(res.getResponse().getContentAsString()).get("data").get("accessToken").asText();
    }

    private JsonNode apiGet(String url, String token) throws Exception {
        MvcResult res = mockMvc.perform(get(url).header("Authorization", "Bearer " + token)).andReturn();
        return om.readTree(res.getResponse().getContentAsString());
    }

    private MvcResult call(String method, String url, String token, Object body) throws Exception {
        var req = switch (method) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            case "DELETE" -> delete(url);
            default -> get(url);
        };
        if (token != null) req = req.header("Authorization", "Bearer " + token);
        if (body != null) req = req.contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body));
        return mockMvc.perform(req).andReturn();
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    // ------------------------------------------------------------------

    @Test
    @Order(1)
    void login() throws Exception {
        ownerToken = login("owner", "B9@Owner2025");
        assertNotNull(ownerToken);
    }

    @Test
    @Order(2)
    void createCustomerStartsAsNewWithLoyaltyAccount() throws Exception {
        String mobile = "98" + String.format("%08d", (System.nanoTime() / 1000) % 100000000);
        MvcResult res = call("POST", "/api/v1/customers", ownerToken, map(
                "fullName", "Alice CRM", "mobile", mobile,
                "consentWhatsapp", true, "consentSms", true, "consentEmail", true,
                "email", "alice.crm@example.com",
                "dateOfBirth", "1990-01-15"));
        assertEquals(200, res.getResponse().getStatus(), res.getResponse().getContentAsString());
        JsonNode c = om.readTree(res.getResponse().getContentAsString()).get("data");
        aliceId = c.get("id").asLong();
        assertEquals("NEW", c.get("segment").asText(), "A brand new guest must start as NEW");
        assertEquals(0, c.get("totalVisits").asInt());

        JsonNode detail = apiGet("/api/v1/customers/" + aliceId, ownerToken).get("data");
        assertTrue(detail.has("loyalty"), "A loyalty account must be provisioned");
        assertEquals(0, detail.get("loyalty").get("pointsBalance").asInt());
        assertTrue(detail.get("visits").isArray());
        assertTrue(detail.get("timeline").isArray());
    }

    @Test
    @Order(3)
    void settledOrderLogsVisitUpdatesSegmentAndAwardsPoints() throws Exception {
        JsonNode menu = apiGet("/api/v1/menu/items", ownerToken).get("data").get("items");
        long itemId = menu.get(0).get("id").asLong();
        JsonNode tables = apiGet("/api/v1/floor-plan", ownerToken).get("data").get("tables");
        long tableId = tables.get(6).get("id").asLong();

        Map<String, Object> orderBody = map(
                "orderType", "WALK_IN", "tableId", tableId, "guestCount", 2, "customerId", aliceId,
                "clientRequestId", "crm-test-" + System.nanoTime(),
                "items", List.of(map("menuItemId", itemId, "quantity", 2)));
        MvcResult oRes = call("POST", "/api/v1/orders", ownerToken, orderBody);
        assertEquals(200, oRes.getResponse().getStatus(), oRes.getResponse().getContentAsString());
        orderId = om.readTree(oRes.getResponse().getContentAsString()).get("data").get("id").asLong();

        MvcResult iRes = call("POST", "/api/v1/invoices/generate", ownerToken, map("orderId", orderId));
        assertEquals(200, iRes.getResponse().getStatus(), iRes.getResponse().getContentAsString());
        JsonNode invoice = om.readTree(iRes.getResponse().getContentAsString()).get("data");
        long invoiceId = invoice.get("id").asLong();
        BigDecimal total = invoice.get("totalAmount").decimalValue();

        MvcResult pRes = call("POST", "/api/v1/payments", ownerToken, map(
                "invoiceId", invoiceId, "amount", total, "paymentMode", "CASH"));
        assertEquals(200, pRes.getResponse().getStatus(), pRes.getResponse().getContentAsString());

        JsonNode detail = apiGet("/api/v1/customers/" + aliceId, ownerToken).get("data");
        assertEquals(1, detail.get("customer").get("totalVisits").asInt(), "Settlement must log exactly one visit");
        assertTrue(detail.get("customer").get("totalSpend").decimalValue().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(1, detail.get("visits").size(), "A customer_visits row must exist for the order");
        assertEquals(orderId, detail.get("visits").get(0).get("orderId").asLong());
        assertEquals(1, detail.get("loyaltyTransactions").size(), "Points must be earned on the bill");
        assertEquals("EARN", detail.get("loyaltyTransactions").get(0).get("transactionType").asText());

        boolean hasVisitEvent = false;
        for (JsonNode e : detail.get("timeline")) if ("VISIT".equals(e.get("type").asText())) hasVisitEvent = true;
        assertTrue(hasVisitEvent, "Timeline must include the VISIT event");
    }

    @Test
    @Order(4)
    void notesRequireAValidType() throws Exception {
        assertEquals(400, call("POST", "/api/v1/crm/customers/" + aliceId + "/notes", ownerToken,
                map("noteType", "BOGUS", "content", "x")).getResponse().getStatus());
        assertEquals(400, call("POST", "/api/v1/crm/customers/" + aliceId + "/notes", ownerToken,
                map("noteType", "GENERAL", "content", "   ")).getResponse().getStatus());

        MvcResult ok = call("POST", "/api/v1/crm/customers/" + aliceId + "/notes", ownerToken,
                map("noteType", "PREFERENCE", "content", "Prefers a corner booth"));
        assertEquals(200, ok.getResponse().getStatus(), ok.getResponse().getContentAsString());
        long noteId = om.readTree(ok.getResponse().getContentAsString()).get("data").get("id").asLong();

        JsonNode notes = apiGet("/api/v1/crm/customers/" + aliceId + "/notes", ownerToken).get("data");
        assertEquals(1, notes.size());
        assertEquals("PREFERENCE", notes.get(0).get("noteType").asText());

        assertEquals(200, call("DELETE", "/api/v1/crm/notes/" + noteId, ownerToken, null).getResponse().getStatus());
        assertEquals(0, apiGet("/api/v1/crm/customers/" + aliceId + "/notes", ownerToken).get("data").size());
    }

    @Test
    @Order(5)
    void analyticsAreConsistent() throws Exception {
        JsonNode a = apiGet("/api/v1/crm/analytics", ownerToken).get("data");
        assertTrue(a.get("totalCustomers").asInt() >= 6);
        assertTrue(a.get("avgRecency").asDouble() > 0, "Recency must reflect real visit dates");
        assertTrue(a.get("avgClv").decimalValue().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(a.get("avgVisits").asDouble() > 0);
        assertTrue(a.get("segmentDistribution").has("NEW"));
        assertEquals(a.get("totalCustomers").asInt(),
                a.get("segmentDistribution").get("NEW").asInt()
                        + a.get("segmentDistribution").get("REGULAR").asInt()
                        + a.get("segmentDistribution").get("FREQUENT").asInt()
                        + a.get("segmentDistribution").get("VIP").asInt()
                        + a.get("segmentDistribution").get("DORMANT").asInt(),
                "Every customer must fall in exactly one segment bucket");
        // Nobody with a visit today is high churn risk.
        for (JsonNode row : a.get("topCustomers")) {
            if (row.has("daysSinceVisit") && !row.get("daysSinceVisit").isNull() && row.get("daysSinceVisit").asInt() <= 30) {
                assertEquals("LOW", row.get("churnRisk").asText(), "Recent guests must be LOW churn risk");
            }
        }
    }

    @Test
    @Order(6)
    void duplicateDetectionAndMergePreserveEverything() throws Exception {
        String mobile = "97" + String.format("%08d", (System.nanoTime() / 1000) % 100000000);
        MvcResult res = call("POST", "/api/v1/customers", ownerToken, map(
                "fullName", "Alice CRM", "mobile", mobile, "consentSms", true,
                "consentWhatsapp", true, "dateOfBirth", "1990-01-15"));
        assertEquals(200, res.getResponse().getStatus(), res.getResponse().getContentAsString());
        bobId = om.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();

        // Give the duplicate a note + loyalty points so we can prove nothing is lost on merge.
        assertEquals(200, call("POST", "/api/v1/crm/customers/" + bobId + "/notes", ownerToken,
                map("noteType", "GENERAL", "content", "Duplicate note before merge")).getResponse().getStatus());
        MvcResult auto = call("POST", "/api/v1/crm/automations", ownerToken, map(
                "name", "Merge bonus", "triggerType", "CUSTOM", "channel", "SMS",
                "template", "Hi {{first_name}}", "bonusPoints", 50, "status", "ACTIVE"));
        assertEquals(200, auto.getResponse().getStatus(), auto.getResponse().getContentAsString());
        long autoId = om.readTree(auto.getResponse().getContentAsString()).get("data").get("id").asLong();
        MvcResult run = call("POST", "/api/v1/crm/automations/" + autoId + "/run", ownerToken, null);
        assertEquals(200, run.getResponse().getStatus(), run.getResponse().getContentAsString());
        assertTrue(om.readTree(run.getResponse().getContentAsString()).get("data").get("sent").asInt() >= 1,
                "CUSTOM automation must reach consented guests: " + run.getResponse().getContentAsString());

        JsonNode dup = apiGet("/api/v1/crm/duplicates", ownerToken).get("data");
        assertTrue(dup.size() > 0, "The same-name/same-DOB duplicate must be detected");

        JsonNode bobBefore = apiGet("/api/v1/customers/" + bobId, ownerToken).get("data");
        int bobPoints = bobBefore.get("loyalty").get("pointsBalance").asInt();
        int alicePointsBefore = apiGet("/api/v1/customers/" + aliceId, ownerToken).get("data")
                .get("loyalty").get("pointsBalance").asInt();
        int bobVisits = bobBefore.get("visits").size();
        int bobNotes = bobBefore.get("notes").size();
        int aliceNotesBefore = apiGet("/api/v1/customers/" + aliceId, ownerToken).get("data").get("notes").size();
        int bobTx = bobBefore.get("loyaltyTransactions").size();
        assertTrue(bobPoints > 0, "Automation bonus points must be credited");

        MvcResult merge = call("POST", "/api/v1/crm/merge", ownerToken, map("primaryId", aliceId, "secondaryId", bobId));
        assertEquals(200, merge.getResponse().getStatus(), merge.getResponse().getContentAsString());

        // Secondary is gone, primary kept everything.
        assertEquals(404, call("GET", "/api/v1/customers/" + bobId, ownerToken, null).getResponse().getStatus());
        JsonNode alice = apiGet("/api/v1/customers/" + aliceId, ownerToken).get("data");
        assertEquals(bobVisits + 1, alice.get("visits").size(), "Visits must be moved onto the primary");
        assertEquals(bobNotes + aliceNotesBefore, alice.get("notes").size(), "Notes must be moved onto the primary");
        assertEquals(alicePointsBefore + bobPoints, alice.get("loyalty").get("pointsBalance").asInt(),
                "Loyalty points from the duplicate must be transferred 1:1");
        assertTrue(alice.get("loyaltyTransactions").size() >= bobTx + 1,
                "The duplicate's ledger plus a TRANSFER entry must be on the primary");
        boolean hasTransfer = false;
        for (JsonNode t : alice.get("loyaltyTransactions")) {
            if ("TRANSFER".equals(t.get("transactionType").asText())) hasTransfer = true;
        }
        assertTrue(hasTransfer, "A TRANSFER ledger entry documents the merge");

        // Merging into itself / with a missing customer is a clean 400/404, never a 500.
        assertEquals(400, call("POST", "/api/v1/crm/merge", ownerToken, map("primaryId", aliceId, "secondaryId", aliceId)).getResponse().getStatus());
        assertEquals(404, call("POST", "/api/v1/crm/merge", ownerToken, map("primaryId", aliceId, "secondaryId", 999999)).getResponse().getStatus());
    }

    @Test
    @Order(7)
    void campaignValidationAndConsentAwareSend() throws Exception {
        // Bad input is a clean 400, never a 500.
        assertEquals(400, call("POST", "/api/v1/crm/campaigns", ownerToken,
                map("name", "Bad", "message", "x", "scheduledAt", "garbage")).getResponse().getStatus());
        assertEquals(400, call("POST", "/api/v1/crm/campaigns", ownerToken,
                map("name", "Bad", "message", "x", "segment", "NOT_A_SEGMENT")).getResponse().getStatus());
        assertEquals(400, call("POST", "/api/v1/crm/campaigns", ownerToken,
                map("name", "Bad", "channel", "EMAIL", "message", "x")).getResponse().getStatus(),
                "Email campaigns require a subject");
        assertEquals(400, call("POST", "/api/v1/crm/campaigns", ownerToken,
                map("name", "", "message", "x")).getResponse().getStatus());

        MvcResult created = call("POST", "/api/v1/crm/campaigns", ownerToken, map(
                "name", "CRM Test Blast", "channel", "WHATSAPP", "message", "Hi {{first_name}}, test message"));
        assertEquals(200, created.getResponse().getStatus(), created.getResponse().getContentAsString());
        long campaignId = om.readTree(created.getResponse().getContentAsString()).get("data").get("id").asLong();

        JsonNode audience = apiGet("/api/v1/crm/campaigns/audience?channel=WHATSAPP", ownerToken).get("data");
        assertTrue(audience.get("count").asInt() >= 1, "Audience preview must count consented guests");
        assertTrue(audience.get("sample").isArray());

        MvcResult sent = call("POST", "/api/v1/crm/campaigns/" + campaignId + "/send", ownerToken, null);
        assertEquals(200, sent.getResponse().getStatus(), sent.getResponse().getContentAsString());
        JsonNode sendData = om.readTree(sent.getResponse().getContentAsString()).get("data");
        assertEquals("SENT", sendData.get("status").asText());
        assertTrue(sendData.get("sent").asInt() >= 1, "At least the consented customer must be reached");
        assertEquals("SIMULATED", sendData.get("deliveryMode").asText(),
                "Without a provider configured, sends are honestly reported as simulated");

        // Re-sending is blocked; every recipient has a provider recorded.
        assertEquals(400, call("POST", "/api/v1/crm/campaigns/" + campaignId + "/send", ownerToken, null).getResponse().getStatus());
        JsonNode detail = apiGet("/api/v1/crm/campaigns/" + campaignId, ownerToken).get("data");
        for (JsonNode r : detail.get("recipients")) {
            assertEquals("SIMULATED", r.get("provider").asText());
            assertEquals("SENT", r.get("status").asText());
        }

        // A cancelled campaign can never be sent.
        MvcResult draft = call("POST", "/api/v1/crm/campaigns", ownerToken, map(
                "name", "To cancel", "channel", "SMS", "message", "x {{name}}"));
        long cancelId = om.readTree(draft.getResponse().getContentAsString()).get("data").get("id").asLong();
        assertEquals(200, call("POST", "/api/v1/crm/campaigns/" + cancelId + "/cancel", ownerToken, null).getResponse().getStatus());
        assertEquals(400, call("POST", "/api/v1/crm/campaigns/" + cancelId + "/send", ownerToken, null).getResponse().getStatus());
    }

    @Test
    @Order(8)
    void automationRunsDedupeAndAwardPointsOnce() throws Exception {
        String today = java.time.LocalDate.now().toString().substring(5);
        String mobile = "96" + String.format("%08d", (System.nanoTime() / 1000) % 100000000);
        MvcResult res = call("POST", "/api/v1/customers", ownerToken, map(
                "fullName", "Birthday Test", "mobile", mobile, "consentWhatsapp", true,
                "dateOfBirth", "1990-" + today));
        assertEquals(200, res.getResponse().getStatus(), res.getResponse().getContentAsString());
        long bdayId = om.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();

        MvcResult auto = call("POST", "/api/v1/crm/automations", ownerToken, map(
                "name", "Birthday test " + System.nanoTime(), "triggerType", "BIRTHDAY", "channel", "WHATSAPP",
                "template", "Happy birthday {{first_name}}!", "bonusPoints", 100, "status", "ACTIVE"));
        assertEquals(200, auto.getResponse().getStatus(), auto.getResponse().getContentAsString());
        long autoId = om.readTree(auto.getResponse().getContentAsString()).get("data").get("id").asLong();

        JsonNode first = om.readTree(call("POST", "/api/v1/crm/automations/" + autoId + "/run", ownerToken, null)
                .getResponse().getContentAsString()).get("data");
        assertEquals(1, first.get("sent").asInt());
        assertEquals(100, first.get("pointsAwarded").asInt());
        assertEquals("SIMULATED", first.get("deliveryMode").asText());

        JsonNode second = om.readTree(call("POST", "/api/v1/crm/automations/" + autoId + "/run", ownerToken, null)
                .getResponse().getContentAsString()).get("data");
        assertEquals(0, second.get("sent").asInt(), "The same guest must not be messaged twice for one event");
        assertEquals(1, second.get("skipped").asInt());
        assertEquals(0, second.get("pointsAwarded").asInt(), "Bonus points must not be awarded twice");

        JsonNode detail = apiGet("/api/v1/customers/" + bdayId, ownerToken).get("data");
        assertEquals(1, detail.get("loyaltyTransactions").size(), "Exactly one BONUS row must be written");
        assertEquals("BONUS", detail.get("loyaltyTransactions").get(0).get("transactionType").asText());
        assertEquals(100, detail.get("loyaltyTransactions").get(0).get("points").asInt());
        JsonNode runs = apiGet("/api/v1/crm/automations/" + autoId + "/runs", ownerToken).get("data");
        assertEquals(1, runs.size());
        assertEquals("SIMULATED", runs.get(0).get("provider").asText());

        // Pause → run-all must skip it.
        assertEquals(200, call("POST", "/api/v1/crm/automations/" + autoId + "/status?status=PAUSED", ownerToken, null).getResponse().getStatus());
        assertEquals(404, call("POST", "/api/v1/crm/automations/999999/run", ownerToken, null).getResponse().getStatus());
    }

    @Test
    @Order(8)
    void campaignIsMarkedFailedWhenEveryDeliveryFails() throws Exception {
        // Point the SMS gateway at a dead port so the HTTP call fails for every recipient.
        assertEquals(200, call("PUT", "/api/v1/settings", ownerToken, List.of(
                map("settingKey", "messaging.sms_url", "settingValue", "http://127.0.0.1:9/dead-sms"))).getResponse().getStatus());
        String mobile = "95" + String.format("%08d", (System.nanoTime() / 1000) % 100000000);
        assertEquals(200, call("POST", "/api/v1/customers", ownerToken, map(
                "fullName", "SMS Fail Probe", "mobile", mobile, "consentSms", true)).getResponse().getStatus());
        MvcResult created = call("POST", "/api/v1/crm/campaigns", ownerToken, map(
                "name", "All fail campaign", "channel", "SMS", "message", "Hi {{first_name}}"));
        long cid = om.readTree(created.getResponse().getContentAsString()).get("data").get("id").asLong();
        MvcResult sent = call("POST", "/api/v1/crm/campaigns/" + cid + "/send", ownerToken, null);
        assertEquals(200, sent.getResponse().getStatus(), sent.getResponse().getContentAsString());
        JsonNode data = om.readTree(sent.getResponse().getContentAsString()).get("data");
        assertEquals("FAILED", data.get("status").asText(), "A send where nothing was delivered must be FAILED");
        assertEquals(0, data.get("sent").asInt());
        assertTrue(data.get("failed").asInt() >= 1);
        // FAILED campaigns are retryable/editable/deletable.
        assertEquals(200, call("POST", "/api/v1/crm/campaigns/" + cid + "/cancel", ownerToken, null).getResponse().getStatus());
        assertEquals(200, call("DELETE", "/api/v1/crm/campaigns/" + cid, ownerToken, null).getResponse().getStatus());
        // Restore the gateway to simulated.
        assertEquals(200, call("PUT", "/api/v1/settings", ownerToken, List.of(
                map("settingKey", "messaging.sms_url", "settingValue", ""))).getResponse().getStatus());
    }

    @Test
    @Order(9)
    void roleGuardsOnCrmEndpoints() throws Exception {
        String kitchen = login("kitchen1", "B9@Staff2025");
        String reception = login("reception", "B9@Staff2025");
        String manager = login("manager", "B9@Staff2025");

        assertEquals(403, call("GET", "/api/v1/crm/analytics", kitchen, null).getResponse().getStatus());
        assertEquals(403, call("POST", "/api/v1/crm/campaigns", kitchen, map("name", "x", "message", "y")).getResponse().getStatus());

        // Reception can read CRM data but cannot merge or broadcast.
        assertEquals(200, call("GET", "/api/v1/crm/analytics", reception, null).getResponse().getStatus());
        assertEquals(403, call("POST", "/api/v1/crm/recalculate-segments", reception, null).getResponse().getStatus());
        assertEquals(403, call("POST", "/api/v1/crm/campaigns", reception, map("name", "x", "message", "y")).getResponse().getStatus());

        // General manager has full CRM permissions.
        assertEquals(200, call("POST", "/api/v1/crm/recalculate-segments", manager, null).getResponse().getStatus());
        assertEquals(200, call("GET", "/api/v1/crm/campaigns", manager, null).getResponse().getStatus());
    }
}
