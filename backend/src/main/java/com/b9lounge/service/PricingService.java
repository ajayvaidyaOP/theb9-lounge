package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.MenuItem;
import com.b9lounge.entity.Order;
import com.b9lounge.entity.OrderItem;
import com.b9lounge.entity.TaxCategory;
import com.b9lounge.repository.TaxCategoryRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Server-side pricing & tax engine. The client NEVER supplies prices, tax rates or totals —
 * they are always recalculated here from the current menu and tax configuration.
 *
 * Line calculation:
 *   lineSubtotal  = (unitPrice + addonsPerUnit) * quantity
 *   taxable       = lineSubtotal - discountAmount
 *   taxAmount     = taxable * taxRatePercent / 100
 *   lineTotal     = taxable + taxAmount
 * Order totals:
 *   subtotal      = Σ lineSubtotal
 *   discountTotal = Σ discountAmount
 *   taxableAmount = subtotal - discountTotal
 *   cgstTotal = sgstTotal = Σ taxAmount / 2  (GST split equally between central & state)
 *   serviceCharge = taxableAmount * serviceChargePercent / 100
 *   roundOff     = rounded(total) - total (nearest rupee) when enabled
 */
@Service
public class PricingService {

    private final TaxCategoryRepository taxCategoryRepository;
    private final SettingsService settings;

    public PricingService(TaxCategoryRepository taxCategoryRepository, SettingsService settings) {
        this.taxCategoryRepository = taxCategoryRepository;
        this.settings = settings;
    }

    public TaxCategory resolveTaxCategory(MenuItem item) {
        if (item.getTaxCategoryId() != null) {
            TaxCategory tc = taxCategoryRepository.findById(item.getTaxCategoryId()).orElse(null);
            if (tc != null && Boolean.TRUE.equals(tc.getIsActive())) {
                return tc;
            }
        }
        // Fallback by food type if no explicit tax category is set.
        String code = Boolean.TRUE.equals(item.getIsAlcoholic()) ? "GST_ALCOHOL_5" : "GST_FOOD_5";
        return taxCategoryRepository.findByCode(code)
                .orElseThrow(() -> ApiException.internal("TAX_CONFIG_MISSING",
                        "Tax configuration '" + code + "' is missing. Contact the administrator."));
    }

    /**
     * Recalculates a single order item line from menu pricing (authoritative).
     */
    public void recalculateLine(OrderItem item, MenuItem menuItem, BigDecimal variantPrice,
                                BigDecimal addonsPerUnit, BigDecimal discountAmount) {
        BigDecimal unitPrice = variantPrice != null ? variantPrice : Money.nz(menuItem.getPrice());
        BigDecimal addons = Money.nz(addonsPerUnit);
        int qty = item.getQuantity() == null || item.getQuantity() <= 0 ? 1 : item.getQuantity();

        TaxCategory tax = resolveTaxCategory(menuItem);
        BigDecimal rate = settings.gstEnabled() ? Money.nz(tax.getRatePercent()) : BigDecimal.ZERO;

        item.setUnitPrice(Money.scale(unitPrice));
        item.setAddonsTotal(Money.scale(addons.multiply(BigDecimal.valueOf(qty))));
        item.setLineSubtotal(Money.scale(unitPrice.add(addons).multiply(BigDecimal.valueOf(qty))));
        item.setDiscountAmount(Money.scale(discountAmount));
        item.setTaxCategoryCode(tax.getCode());
        item.setTaxRatePercent(Money.scale(rate));

        BigDecimal taxable = item.getLineSubtotal().subtract(item.getDiscountAmount());
        if (taxable.signum() < 0) {
            taxable = BigDecimal.ZERO;
        }
        Boolean comp = item.getIsComplimentary();
        if (Boolean.TRUE.equals(comp)) {
            item.setTaxAmount(Money.zero());
            item.setLineTotal(Money.zero());
            item.setDiscountAmount(Money.scale(item.getLineSubtotal()));
            return;
        }
        BigDecimal taxAmount = Money.percentOf(taxable, rate);
        item.setTaxAmount(taxAmount);
        item.setLineTotal(Money.scale(taxable.add(taxAmount)));
    }

    /**
     * Recalculates all order-level totals from the (already priced) item lines.
     * Cancelled items are excluded from totals.
     */
    public void recalculateOrder(Order order, List<OrderItem> items) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;

        for (OrderItem item : items) {
            if ("CANCELLED".equalsIgnoreCase(item.getStatus())) {
                continue;
            }
            subtotal = subtotal.add(Money.nz(item.getLineSubtotal()));
            discount = discount.add(Money.nz(item.getDiscountAmount()));
            taxTotal = taxTotal.add(Money.nz(item.getTaxAmount()));
        }
        subtotal = Money.scale(subtotal);
        discount = Money.scale(discount);
        BigDecimal taxable = Money.scale(subtotal.subtract(discount));
        BigDecimal cgst = Money.scale(taxTotal.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP));
        BigDecimal sgst = Money.scale(taxTotal.subtract(cgst));

        BigDecimal serviceCharge = Money.percentOf(taxable, settings.serviceChargePercent());
        BigDecimal gross = Money.scale(taxable.add(taxTotal).add(serviceCharge));

        BigDecimal roundOff = BigDecimal.ZERO;
        BigDecimal total = gross;
        if (settings.roundOffEnabled()) {
            total = gross.setScale(0, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP);
            roundOff = Money.scale(total.subtract(gross));
        }

        order.setSubtotal(subtotal);
        order.setDiscountTotal(discount);
        order.setTaxableAmount(taxable);
        order.setCgstTotal(cgst);
        order.setSgstTotal(sgst);
        order.setServiceCharge(serviceCharge);
        order.setRoundOff(roundOff);
        order.setTotalAmount(Money.scale(total));
    }

    /**
     * Applies a bill-level discount proportionally across active order items and recalculates.
     */
    public void applyOrderDiscount(Order order, List<OrderItem> items, BigDecimal discountTotal) {
        BigDecimal base = BigDecimal.ZERO;
        for (OrderItem i : items) {
            if (!"CANCELLED".equalsIgnoreCase(i.getStatus())) {
                base = base.add(Money.nz(i.getLineSubtotal()));
            }
        }
        BigDecimal requested = Money.nz(discountTotal);
        if (base.signum() <= 0 || requested.signum() <= 0) {
            recalculateOrder(order, items);
            return;
        }
        BigDecimal applied = requested.min(base);
        for (OrderItem i : items) {
            if ("CANCELLED".equalsIgnoreCase(i.getStatus())) {
                continue;
            }
            BigDecimal share = Money.nz(i.getLineSubtotal())
                    .multiply(applied)
                    .divide(base, 2, RoundingMode.HALF_UP);
            BigDecimal itemDiscount = Money.scale(share);
            BigDecimal taxable = Money.nz(i.getLineSubtotal()).subtract(itemDiscount);
            if (taxable.signum() < 0) taxable = BigDecimal.ZERO;
            i.setDiscountAmount(itemDiscount);
            BigDecimal taxAmount = Money.percentOf(taxable, Money.nz(i.getTaxRatePercent()));
            i.setTaxAmount(taxAmount);
            i.setLineTotal(Money.scale(taxable.add(taxAmount)));
        }
        recalculateOrder(order, items);
    }

    public static Map<String, BigDecimal> splitTax(BigDecimal taxTotal) {
        BigDecimal cgst = Money.scale(taxTotal.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP));
        BigDecimal sgst = Money.scale(taxTotal.subtract(cgst));
        return Map.of("cgst", cgst, "sgst", sgst);
    }
}
