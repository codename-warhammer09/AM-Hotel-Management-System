package com.amhotel.model;

/** The five payroll groups and the values used when a new hotel is initialized. */
public enum Department {
    HOUSEKEEPING("Housekeeping", 15, 25_000),
    ADMINISTRATION("Administration", 4, 45_000),
    KITCHEN("Kitchen / Catering", 6, 32_000),
    IT_SUPPORT("IT Support", 2, 50_000),
    SECURITY("Security", 5, 28_000);

    private final String displayName;
    private final int defaultHeadcount;
    private final double defaultSalary;

    Department(String displayName, int defaultHeadcount, double defaultSalary) {
        this.displayName = displayName;
        this.defaultHeadcount = defaultHeadcount;
        this.defaultSalary = defaultSalary;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getDefaultHeadcount() {
        return defaultHeadcount;
    }

    public double getDefaultSalary() {
        return defaultSalary;
    }
}
