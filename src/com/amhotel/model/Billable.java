package com.amhotel.model;

/** A small contract shared by invoices that expose a final amount due. */
public interface Billable {
    double getTotal();
}
