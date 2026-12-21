package com.amhotel.model;

/** Indicates whether a guest is domestic or international. */
public enum GuestCategory {
    DOMESTIC("Domestic"),
    INTERNATIONAL("International"),
    UNKNOWN("Unknown (legacy)");

    private final String displayName;

    GuestCategory(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
