package com.amhotel.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A settled or estimated bill, with room charges and separately listed extras.
 */
public final class Invoice implements Billable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int nights;
    private final double roomCharges;
    private final ArrayList<InvoiceLine> addOns;
    private final double subtotal;
    private final double discountPercent;
    private final double discountAmount;
    private final double total;

    public Invoice(int nights, double roomCharges, List<InvoiceLine> addOns) {
        this(nights, roomCharges, addOns, 0);
    }

    public Invoice(int nights, double roomCharges, List<InvoiceLine> addOns, double discountPercent) {
        if (nights < 1 || !Double.isFinite(roomCharges) || roomCharges < 0) {
            throw new IllegalArgumentException("Invoice stay details are invalid.");
        }
        if (addOns == null || !Double.isFinite(discountPercent)
                || discountPercent < 0 || discountPercent > 100
                || addOns.stream().anyMatch(line -> line == null)) {
            throw new IllegalArgumentException("Invoice expenses or discount are invalid.");
        }
        this.nights = nights;
        this.roomCharges = roomCharges;
        this.addOns = new ArrayList<>(addOns);
        this.subtotal = roomCharges + this.addOns.stream().mapToDouble(InvoiceLine::getLineTotal).sum();
        if (!Double.isFinite(subtotal)) {
            throw new IllegalArgumentException("Invoice subtotal must be a finite amount.");
        }
        this.discountPercent = discountPercent;
        double roundedDiscount = BigDecimal.valueOf(subtotal)
                .multiply(BigDecimal.valueOf(discountPercent))
                .movePointLeft(2)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
        this.discountAmount = Math.min(subtotal, roundedDiscount);
        this.total = Math.max(0, subtotal - discountAmount);
    }

    public int getNights() {
        return nights;
    }

    public double getRoomCharges() {
        return roomCharges;
    }

    public List<InvoiceLine> getAddOns() {
        return Collections.unmodifiableList(addOns);
    }

    public double getSubtotal() {
        return subtotal == 0 ? roomCharges + addOns.stream().mapToDouble(InvoiceLine::getLineTotal).sum() : subtotal;
    }

    public double getDiscountPercent() {
        return discountPercent;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    @Override
    public double getTotal() {
        return total;
    }
}
