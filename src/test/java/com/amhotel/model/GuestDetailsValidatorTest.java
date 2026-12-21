package com.amhotel.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GuestDetailsValidatorTest {
    @Test
    void normalizesPakistaniMobileFormatsAndRejectsLandlinesAndPlaceholders() {
        assertEquals("03001234567", GuestDetailsValidator.normalizePhoneNumber(
                "0300-1234567", GuestCategory.DOMESTIC));
        assertEquals("03001234567", GuestDetailsValidator.normalizePhoneNumber(
                "+92 300 1234567", GuestCategory.DOMESTIC));
        assertEquals("03001234567", GuestDetailsValidator.normalizePhoneNumber(
                "0092-300-1234567", GuestCategory.DOMESTIC));
        assertEquals("03001234567", GuestDetailsValidator.normalizePhoneNumber(
                "923001234567", GuestCategory.DOMESTIC));

        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizePhoneNumber(
                "042-12345678", GuestCategory.DOMESTIC));
        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizePhoneNumber(
                "0300-0000000", GuestCategory.DOMESTIC));
        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizePhoneNumber(
                "0311-1111111", GuestCategory.DOMESTIC));
    }

    @Test
    void normalizesInternationalNumbersToE164AndRejectsInvalidValues() {
        assertEquals("+442079460958", GuestDetailsValidator.normalizePhoneNumber(
                "+44 20-7946-0958", GuestCategory.INTERNATIONAL));
        assertEquals("+442079460958", GuestDetailsValidator.normalizePhoneNumber(
                "0044 20-7946-0958", GuestCategory.INTERNATIONAL));

        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizePhoneNumber(
                "020 7946 0958", GuestCategory.INTERNATIONAL));
        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizePhoneNumber(
                "+442079460958 ext. 123", GuestCategory.INTERNATIONAL));
    }

    @Test
    void normalizesCnicsAndRejectsMalformedOrPlaceholderIdentityNumbers() {
        assertEquals("35202-1234567-1", GuestDetailsValidator.formatCnicInput("3520212345671"));
        assertEquals("35202-1234567-1",
                GuestDetailsValidator.formatCnicInput("35202-1234567-1"));
        assertEquals("3520212345671", GuestDetailsValidator.normalizeIdentificationNumber(
                "35202-1234567-1", GuestCategory.DOMESTIC, IdentificationType.CNIC));
        assertEquals("3520212345671", GuestDetailsValidator.normalizeIdentificationNumber(
                "3520212345671", GuestCategory.DOMESTIC, IdentificationType.B_FORM));

        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizeIdentificationNumber(
                "95202-1234567-1", GuestCategory.DOMESTIC, IdentificationType.CNIC));
        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizeIdentificationNumber(
                "3520-21234567-1", GuestCategory.DOMESTIC, IdentificationType.CNIC));
        assertThrows(IllegalArgumentException.class, () -> GuestDetailsValidator.normalizeIdentificationNumber(
                "11111-1111111-1", GuestCategory.DOMESTIC, IdentificationType.B_FORM));
    }

    @Test
    void requiresPassportForInternationalGuestsAndKeepsPassportFormatsFlexible() {
        Guest guest = new Guest("Alex Smith", "+44 20-7946-0958", " AB 123-456 ",
                GuestCategory.INTERNATIONAL, IdentificationType.PASSPORT);

        assertEquals("+442079460958", guest.getContactNumber());
        assertEquals("AB 123-456", guest.getIdentificationNumber());
        assertEquals(GuestCategory.INTERNATIONAL, guest.getCategory());
        assertEquals(IdentificationType.PASSPORT, guest.getIdentificationType());
        assertEquals("3520212345671", GuestDetailsValidator.normalizeIdentificationSearch(
                "35202-1234567-1"));

        assertThrows(IllegalArgumentException.class, () -> new Guest("Guest", "03001234567",
                "3520212345671", GuestCategory.INTERNATIONAL, IdentificationType.CNIC));
    }
}
