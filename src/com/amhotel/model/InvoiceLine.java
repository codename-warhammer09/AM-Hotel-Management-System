package com.amhotel.model;

import java.io.Serializable;

public final class InvoiceLine implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String description;
    private final int quantity;
    private final double unitPrice;

    public InvoiceLine(String description, int quantity, double unitPrice) {
        if (description == null || description.isBlank() || quantity < 1
                || !Double.isFinite(unitPrice) || unitPrice < 0) {
            throw new IllegalArgumentException("Invoice line details are invalid.");
        }
        this.description = description.trim();
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public String getDescription() {
        return description;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public double getLineTotal() {
        return quantity * unitPrice;
    }
}
