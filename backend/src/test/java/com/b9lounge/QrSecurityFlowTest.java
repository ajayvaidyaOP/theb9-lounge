package com.b9lounge;

import com.b9lounge.entity.QrCode;
import com.b9lounge.entity.RestaurantTable;
import com.b9lounge.repository.QrCodeRepository;
import com.b9lounge.repository.RestaurantTableRepository;
import com.b9lounge.service.QrTokenService;
import com.b9lounge.service.QrVerificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QrSecurityFlowTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired QrCodeRepository qrCodeRepository;
    @Autowired RestaurantTableRepository tableRepository;
    @Autowired QrTokenService qrTokenService;
    @Autowired QrVerificationService qrVerificationService;

    private QrCode firstActiveQr() {
        return qrCodeRepository.findByStatus("ACTIVE").stream().findFirst().orElseThrow();
    }

    @Test
    void publicMenuIsViewableWithoutSession() throws Exception {
        mockMvc.perform(get("/api/v1/qr/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    void scanExposesNoInternalDatabaseIds() throws Exception {
        QrCode qr = firstActiveQr();
        MvcResult res = mockMvc.perform(get("/api/v1/qr/scan/" + qr.getTokenId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.proof").exists())
                .andExpect(jsonPath("$.data.window").exists())
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).get("data");
        assertFalse(data.has("tableId"), "Scan response must not expose internal table id");
        assertFalse(data.has("id"), "Scan response must not expose internal QR id");
        assertFalse(data.has("secretSalt"), "Secret must never be exposed");
        // Table number is the display label only, never a DB identifier.
        assertNotNull(data.get("tokenId"));
    }

    @Test
    void forgedProofIsRejected() throws Exception {
        QrCode qr = firstActiveQr();
        QrTokenService.ProofBundle proof = qrTokenService.issueProof(qr);
        String body = objectMapper.writeValueAsString(Map.of(
                "tokenId", qr.getTokenId(), "window", proof.window(), "proof", "forged-proof-value",
                "latitude", new BigDecimal("18.5362000"), "longitude", new BigDecimal("73.8939000")));
        mockMvc.perform(post("/api/v1/qr/verify").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("QR_INVALID"));
    }

    @Test
    void outsideGeofenceIsBlockedWithExactMessage() throws Exception {
        QrCode qr = firstActiveQr();
        QrTokenService.ProofBundle proof = qrTokenService.issueProof(qr);
        // Far-away coordinates (Mumbai), ~120 km from the restaurant in Pune.
        String body = objectMapper.writeValueAsString(Map.of(
                "tokenId", qr.getTokenId(), "window", proof.window(), "proof", proof.proof(),
                "latitude", new BigDecimal("19.0760000"), "longitude", new BigDecimal("72.8777000"),
                "deviceFingerprint", "test-device-outside"));
        mockMvc.perform(post("/api/v1/qr/verify").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("QR_VERIFICATION_FAILED"))
                .andExpect(jsonPath("$.message").value("You're outside THE B9 LOUNGE. Table ordering is available only inside the restaurant."));
    }

    @Test
    void insideGeofenceCreatesSessionAndAllowsOrderWithServerPricing() throws Exception {
        QrCode qr = firstActiveQr();
        QrTokenService.ProofBundle proof = qrTokenService.issueProof(qr);
        String device = "test-device-inside-" + System.nanoTime();
        String verifyBody = objectMapper.writeValueAsString(Map.of(
                "tokenId", qr.getTokenId(), "window", proof.window(), "proof", proof.proof(),
                "latitude", new BigDecimal("18.5362500"), "longitude", new BigDecimal("73.8939500"),
                "deviceFingerprint", device));
        MvcResult verifyRes = mockMvc.perform(post("/api/v1/qr/verify").contentType(MediaType.APPLICATION_JSON).content(verifyBody))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = objectMapper.readTree(verifyRes.getResponse().getContentAsString()).get("data");
        String sessionToken = data.get("sessionToken").asText();
        assertNotNull(sessionToken);

        // Fetch menu to get a real item and its price.
        MvcResult menuRes = mockMvc.perform(get("/api/v1/qr/menu")).andExpect(status().isOk()).andReturn();
        JsonNode items = objectMapper.readTree(menuRes.getResponse().getContentAsString()).get("data").get("items");
        long menuItemId = items.get(0).get("id").asLong();
        BigDecimal menuPrice = items.get(0).get("price").decimalValue();

        // Attempt to tamper with client-side price (extra "price" field must be ignored).
        String orderBody = "{\"sessionToken\":\"" + sessionToken + "\",\"orderType\":\"DINE_IN_QR\","
                + "\"clientRequestId\":\"test-req-" + System.nanoTime() + "\","
                + "\"latitude\":18.5362500,\"longitude\":73.8939500,\"deviceFingerprint\":\"" + device + "\","
                + "\"items\":[{\"menuItemId\":" + menuItemId + ",\"quantity\":2,\"price\":1.00,\"unitPrice\":1.00}]}";
        MvcResult orderRes = mockMvc.perform(post("/api/v1/qr/order").contentType(MediaType.APPLICATION_JSON).content(orderBody))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode order = objectMapper.readTree(orderRes.getResponse().getContentAsString()).get("data");
        BigDecimal unitPrice = order.get("items").get(0).get("unitPrice").decimalValue();
        assertEquals(0, menuPrice.compareTo(unitPrice), "Server must use authoritative menu price, ignoring client-supplied price");
        // Line subtotal = 2 * menu price; tax at 5% on top.
        assertEquals(0, menuPrice.multiply(BigDecimal.valueOf(2)).compareTo(order.get("subtotal").decimalValue()));
        BigDecimal expectedTax = menuPrice.multiply(BigDecimal.valueOf(2)).multiply(new BigDecimal("0.05")).setScale(2, java.math.RoundingMode.HALF_UP);
        assertEquals(0, expectedTax.compareTo(order.get("cgstTotal").decimalValue().add(order.get("sgstTotal").decimalValue())));
    }

    @Test
    void orderWithoutSessionIsRejected() throws Exception {
        String orderBody = "{\"orderType\":\"DINE_IN_QR\",\"items\":[{\"menuItemId\":1,\"quantity\":1}]}";
        mockMvc.perform(post("/api/v1/qr/order").contentType(MediaType.APPLICATION_JSON).content(orderBody))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void haversineDistanceIsAccurate() {
        // Pune restaurant to a point ~111m north (0.001 deg latitude ≈ 111m).
        BigDecimal d = QrVerificationService.haversineMeters(new BigDecimal("18.5362000"), new BigDecimal("73.8939000"),
                new BigDecimal("18.5372000"), new BigDecimal("73.8939000"));
        assertTrue(d.doubleValue() > 100 && d.doubleValue() < 125, "Distance should be ~111m but was " + d);
    }
}
