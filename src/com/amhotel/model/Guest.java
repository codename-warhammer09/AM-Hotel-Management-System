package com.amhotel.model;

/** A hotel guest, including the contact detail used at the front desk. */
public final class Guest extends Person {
    private static final long serialVersionUID = 1L;

    private final String contactNumber;

    public Guest(String fullName, String contactNumber, String identificationNumber) {
        super(fullName, identificationNumber);
        if (contactNumber == null || contactNumber.isBlank()) {
            throw new IllegalArgumentException("Contact number cannot be empty.");
        }
        this.contactNumber = contactNumber.trim();
    }

    public String getContactNumber() {
        return contactNumber;
    }
}
