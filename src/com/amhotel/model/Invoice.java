package com.amhotel.model;

import java.io.Serializable;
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
    private final double total;

    public Invoice(int nights, double roomCharges, List<InvoiceLine> addOns) {
        if (nights < 1 || !Double.isFinite(roomCharges) || roomCharges < 0) {
            throw new IllegalArgumentException("Invoice stay details are invalid.");
        }
        this.nights = nights;
        this.roomCharges = roomCharges;
        this.addOns = new ArrayList<>(addOns);
        this.total = roomCharges + this.addOns.stream().mapToDouble(InvoiceLine::getLineTotal).sum();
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

    @Override
    public double getTotal() {
        return total;
    }
}
