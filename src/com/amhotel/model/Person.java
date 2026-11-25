package com.amhotel.model;

import java.io.Serializable;

/** Common identity details shared by guests and hotel staff. */
public abstract class Person implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String fullName;
    private final String identificationNumber;

    protected Person(String fullName, String identificationNumber) {
        this.fullName = requireText(fullName, "Name");
        this.identificationNumber = requireText(identificationNumber, "Identification number");
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " cannot be empty.");
        }
        return value.trim();
    }

    public String getFullName() {
        return fullName;
    }

    public String getIdentificationNumber() {
        return identificationNumber;
    }
}
