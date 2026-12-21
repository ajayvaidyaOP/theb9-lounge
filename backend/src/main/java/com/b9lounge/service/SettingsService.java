package com.b9lounge.service;

import com.b9lounge.entity.RestaurantSetting;
import com.b9lounge.repository.RestaurantSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Typed, cached access to restaurant settings. All business config (tax rates, QR security,
 * loyalty, printer, etc.) is read through here — never hard-coded in services.
 */
@Service
public class SettingsService {

    private final RestaurantSettingRepository repository;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public SettingsService(RestaurantSettingRepository repository) {
        this.repository = repository;
    }

    private String raw(String key, String fallback) {
        String cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        String value = repository.findBySettingKey(key).map(RestaurantSetting::getSettingValue).orElse(fallback);
        if (value == null) {
            value = fallback;
        }
        cache.put(key, value);
        return value;
    }

    public String getString(String key, String fallback) {
        String v = raw(key, fallback);
        return v == null ? fallback : v;
    }

    public boolean getBool(String key, boolean fallback) {
        String v = raw(key, String.valueOf(fallback));
        return "true".equalsIgnoreCase(v) || "1".equals(v);
    }

    public int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(raw(key, String.valueOf(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    public BigDecimal getDecimal(String key, BigDecimal fallback) {
        try {
            return new BigDecimal(raw(key, fallback.toPlainString()).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    public long getLong(String key, long fallback) {
        try {
            return Long.parseLong(raw(key, String.valueOf(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    @Transactional
    public RestaurantSetting set(String key, String value, Long updatedBy) {
        RestaurantSetting setting = repository.findBySettingKey(key).orElse(null);
        if (setting == null) {
            setting = new RestaurantSetting();
            setting.setSettingKey(key);
            setting.setValueType("STRING");
            setting.setCategory("CUSTOM");
            setting.setIsPublic(false);
        }
        setting.setSettingValue(value);
        setting.setUpdatedBy(updatedBy);
        RestaurantSetting saved = repository.save(setting);
        cache.remove(key);
        return saved;
    }

    public void evict(String key) {
        if (key == null) {
            cache.clear();
        } else {
            cache.remove(key);
        }
    }

    public List<RestaurantSetting> listAll() {
        return repository.findAllByOrderByCategoryAscSettingKeyAsc();
    }

    public List<RestaurantSetting> listPublic() {
        return repository.findByIsPublicTrue();
    }

    public Map<String, String> publicMap() {
        Map<String, String> map = new java.util.LinkedHashMap<>();
        for (RestaurantSetting s : listPublic()) {
            map.put(s.getSettingKey(), s.getSettingValue());
        }
        return map;
    }

    // ---- Convenience getters for the most-used settings ----

    public String restaurantName() {
        return getString("restaurant.name", "THE B9 LOUNGE");
    }

    public String timezone() {
        return getString("restaurant.timezone", "Asia/Kolkata");
    }

    public boolean gstEnabled() {
        return getBool("business.gst_enabled", true);
    }

    public BigDecimal serviceChargePercent() {
        return getDecimal("business.service_charge_percent", BigDecimal.ZERO);
    }

    public boolean roundOffEnabled() {
        return getBool("business.round_off_enabled", true);
    }

    public boolean qrOrderingEnabled() {
        return getBool("qr.ordering_enabled", true);
    }

    public boolean qrGeofenceEnabled() {
        return getBool("qr.geofence_enabled", true);
    }

    public BigDecimal qrLatitude() {
        return getDecimal("qr.latitude", new BigDecimal("18.5362000"));
    }

    public BigDecimal qrLongitude() {
        return getDecimal("qr.longitude", new BigDecimal("73.8939000"));
    }

    public int qrRadiusMeters() {
        return getInt("qr.radius_meters", 120);
    }

    public boolean qrRequireWifi() {
        return getBool("qr.require_wifi", false);
    }

    public List<String> qrAllowedSsids() {
        String json = getString("qr.allowed_ssids", "[]");
        List<String> out = new java.util.ArrayList<>();
        int i = 0;
        while ((i = json.indexOf('"', i)) >= 0) {
            int end = json.indexOf('"', i + 1);
            if (end < 0) break;
            out.add(json.substring(i + 1, end));
            i = end + 1;
        }
        return out;
    }

    public boolean qrRequireStaffPin() {
        return getBool("qr.require_staff_pin", false);
    }

    public boolean qrAllowPinFallback() {
        return getBool("qr.allow_table_pin_fallback", true);
    }

    public int qrSessionDurationMinutes() {
        return getInt("qr.session_duration_minutes", 120);
    }

    public int qrMaxOrdersPerSession() {
        return getInt("qr.max_orders_per_session", 20);
    }

    public int qrTokenExpiryMinutes() {
        return getInt("qr.token_expiry_minutes", 30);
    }

    public int qrVerifyIntervalSeconds() {
        return getInt("qr.verify_interval_seconds", 600);
    }

    public int slotDurationMinutes() {
        return getInt("business.slot_duration_minutes", 90);
    }

    public int tableTurnaroundMinutes() {
        return getInt("business.table_turnaround_minutes", 15);
    }

    public int maxAdvanceDays() {
        return getInt("business.max_advance_days", 30);
    }

    public boolean depositEnabled() {
        return getBool("business.deposit_enabled", false);
    }

    public BigDecimal depositAmount() {
        return getDecimal("business.deposit_amount", new BigDecimal("1000.00"));
    }

    public boolean loyaltyEnabled() {
        return getBool("loyalty.enabled", true);
    }

    public int pointsPerHundred() {
        return getInt("loyalty.points_per_100", 5);
    }

    public BigDecimal redeemValue() {
        return getDecimal("loyalty.redeem_value", BigDecimal.ONE);
    }

    public int minRedeemPoints() {
        return getInt("loyalty.min_redeem_points", 100);
    }

    public int kitchenDelayMinutes() {
        return getInt("notification.kitchen_delay_minutes", 20);
    }

    public int barDelayMinutes() {
        return getInt("notification.bar_delay_minutes", 10);
    }

    public int legalDrinkingAge() {
        return getInt("alcohol.legal_drinking_age", 21);
    }

    public boolean alcoholServiceEnabled() {
        return getBool("alcohol.service_enabled", true);
    }

    public boolean requireAgeVerification() {
        return getBool("alcohol.require_age_verification", true);
    }

    public boolean feedbackEnabled() {
        return getBool("feedback.enabled", true);
    }
}
