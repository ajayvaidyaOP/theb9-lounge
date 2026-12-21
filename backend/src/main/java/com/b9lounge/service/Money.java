package com.b9lounge.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Centralised money helpers. All monetary values are BigDecimal rounded HALF_UP to 2 decimals. */
public final class Money {

    private Money() {
    }

    public static BigDecimal of(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal of(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static BigDecimal scale(BigDecimal value) {
        return nz(value).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal multiply(BigDecimal a, BigDecimal b) {
        return scale(nz(a).multiply(nz(b)));
    }

    public static BigDecimal multiply(BigDecimal a, int qty) {
        return scale(nz(a).multiply(BigDecimal.valueOf(qty)));
    }

    public static BigDecimal percentOf(BigDecimal base, BigDecimal percent) {
        return scale(nz(base).multiply(nz(percent)).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
    }

    public static BigDecimal add(BigDecimal... values) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : values) {
            sum = sum.add(nz(v));
        }
        return scale(sum);
    }
}
