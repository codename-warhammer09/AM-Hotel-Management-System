package com.amhotel.model;

/** Identity document types collected during guest registration. */
public enum IdentificationType {
    CNIC("CNIC"),
    B_FORM("B-Form / CRC"),
    PASSPORT("Passport"),
    UNKNOWN("Unknown (legacy)");

    private final String displayName;

    IdentificationType(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
