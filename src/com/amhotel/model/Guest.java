package com.amhotel.model;

/** A hotel guest, including the contact detail used at the front desk. */
public final class Guest extends Person {
    private static final long serialVersionUID = 1L;

    private final String contactNumber;
    private final GuestCategory category;
    private final IdentificationType identificationType;

    public Guest(String fullName, String contactNumber, String identificationNumber) {
        this(fullName, contactNumber, identificationNumber, GuestCategory.DOMESTIC, IdentificationType.CNIC);
    }

    public Guest(String fullName, String contactNumber, String identificationNumber,
                 GuestCategory category, IdentificationType identificationType) {
        super(fullName, GuestDetailsValidator.normalizeIdentificationNumber(
                identificationNumber, category, identificationType));
        this.contactNumber = GuestDetailsValidator.normalizePhoneNumber(contactNumber, category);
        this.category = category;
        this.identificationType = identificationType;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public GuestCategory getCategory() {
        return category == null ? GuestCategory.UNKNOWN : category;
    }

    public IdentificationType getIdentificationType() {
        return identificationType == null ? IdentificationType.UNKNOWN : identificationType;
    }
}
