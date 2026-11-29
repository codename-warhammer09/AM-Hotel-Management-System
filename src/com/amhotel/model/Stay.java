package com.amhotel.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One guest's visit, retained after checkout so the directory has a useful history.
 */
public final class Stay implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String reference = UUID.randomUUID().toString();
    private final int roomNumber;
    private final Guest guest;
    private final LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Invoice invoice;

    public Stay(int roomNumber, Guest guest, LocalDate checkInDate) {
        if (roomNumber < 1 || guest == null || checkInDate == null) {
            throw new IllegalArgumentException("A room, guest, and valid check-in date are required.");
        }
        this.roomNumber = roomNumber;
        this.guest = guest;
        this.checkInDate = checkInDate;
    }

    public String getReference() {
        return reference;
    }

    public int getRoomNumber() {
        return roomNumber;
    }

    public Guest getGuest() {
        return guest;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public boolean isActive() {
        return checkOutDate == null;
    }

    public void complete(LocalDate date, Invoice invoice) {
        if (!isActive() || date == null || date.isBefore(checkInDate) || invoice == null) {
            throw new IllegalStateException("This stay cannot be checked out with those details.");
        }
        this.checkOutDate = date;
        this.invoice = invoice;
    }

    public void reopenAfterFailedSave(Invoice expectedInvoice) {
        if (isActive() || invoice != expectedInvoice) {
            throw new IllegalStateException("This stay cannot be restored after the failed checkout save.");
        }
        checkOutDate = null;
        invoice = null;
    }
}
