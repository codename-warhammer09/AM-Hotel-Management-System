package com.amhotel.service;

import com.amhotel.model.InvoiceLine;

/** The standard extras the front desk can put on a guest's bill. */
public enum AddOnService {
    MEALS("Meal service", 1_500),
    LAUNDRY("Laundry", 500),
    AIRPORT_TRANSFER("Airport transfer", 2_500);

    private final String displayName;
    private final double price;

    AddOnService(String displayName, double price) {
        this.displayName = displayName;
        this.price = price;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getPrice() {
        return price;
    }

    public InvoiceLine toInvoiceLine() {
        return new InvoiceLine(displayName, 1, price);
    }

    @Override
    public String toString() {
        return displayName + " (Rs. " + String.format("%.2f", price) + ")";
    }
}
