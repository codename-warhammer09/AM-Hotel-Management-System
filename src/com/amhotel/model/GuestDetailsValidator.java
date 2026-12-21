package com.amhotel.model;

import java.util.regex.Pattern;

/** Shared normalization and validation rules for new guest records. */
public final class GuestDetailsValidator {
    private static final Pattern CNIC_FORMAT = Pattern.compile("[0-9]{5}-?[0-9]{7}-?[0-9]");
    private static final Pattern DOMESTIC_MOBILE = Pattern.compile("3[0-9]{9}");
    private static final Pattern E164 = Pattern.compile("\\+[1-9][0-9]{1,14}");
    private static final Pattern PHONE_CHARACTERS = Pattern.compile("[+0-9\\s-]+");

    private GuestDetailsValidator() {}

    public static String normalizePhoneNumber(String value, GuestCategory category) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Contact number cannot be empty.");
        }
        if (category == null || category == GuestCategory.UNKNOWN) {
            throw new IllegalArgumentException("Select whether the guest is domestic or international.");
        }

        String input = value.trim();
        if (!PHONE_CHARACTERS.matcher(input).matches()) {
            throw new IllegalArgumentException("Contact number may contain digits, spaces, dashes, and a country prefix.");
        }
        String compact = input.replaceAll("[\\s-]", "");
        return category == GuestCategory.DOMESTIC
                ? normalizePakistaniMobile(compact)
                : normalizeInternationalNumber(compact);
    }

    public static String normalizeIdentificationNumber(String value, GuestCategory category,
                                                       IdentificationType identificationType) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Identification number cannot be empty.");
        }
        if (category == null || category == GuestCategory.UNKNOWN
                || identificationType == null || identificationType == IdentificationType.UNKNOWN) {
            throw new IllegalArgumentException("Select a valid guest category and identification type.");
        }

        boolean domesticWithWrongType = category == GuestCategory.DOMESTIC
                && identificationType != IdentificationType.CNIC
                && identificationType != IdentificationType.B_FORM;
        boolean internationalWithWrongType = category == GuestCategory.INTERNATIONAL
                && identificationType != IdentificationType.PASSPORT;
        if (domesticWithWrongType || internationalWithWrongType) {
            throw new IllegalArgumentException(
                    "Domestic guests need a CNIC or B-Form; international guests need a passport.");
        }

        String input = value.trim();
        if (identificationType == IdentificationType.PASSPORT) {
            return input;
        }
        if (!CNIC_FORMAT.matcher(input).matches()) {
            throw new IllegalArgumentException("CNIC / B-Form must use 13 digits in XXXXX-XXXXXXX-X format.");
        }

        String digits = input.replace("-", "");
        char provinceDigit = digits.charAt(0);
        if (provinceDigit < '1' || provinceDigit > '8') {
            throw new IllegalArgumentException("CNIC / B-Form must start with a Pakistani administrative code from 1 to 8.");
        }
        if (allDigitsMatch(digits)) {
            throw new IllegalArgumentException("Enter a real CNIC / B-Form, not a repeated-digit placeholder.");
        }
        return digits;
    }

    public static String normalizeIdentificationSearch(String value) {
        if (value == null) {
            return "";
        }
        String input = value.trim();
        return CNIC_FORMAT.matcher(input).matches() ? input.replace("-", "") : input;
    }

    public static String formatCnicInput(String value) {
        if (value == null) {
            return "";
        }
        String digits = value.replaceAll("[^0-9]", "");
        StringBuilder masked = new StringBuilder(digits.length() + 2);
        for (int index = 0; index < digits.length(); index++) {
            if (index == 5 || index == 12) {
                masked.append('-');
            }
            masked.append(digits.charAt(index));
        }
        return masked.toString();
    }

    private static String normalizePakistaniMobile(String compact) {
        String nationalNumber;
        if (compact.startsWith("+")) {
            if (!compact.startsWith("+92")) {
                throw invalidPakistaniMobile();
            }
            nationalNumber = compact.substring(3);
        } else if (compact.startsWith("0092")) {
            nationalNumber = compact.substring(4);
        } else if (compact.startsWith("92")) {
            nationalNumber = compact.substring(2);
        } else if (compact.startsWith("0")) {
            nationalNumber = compact.substring(1);
        } else {
            nationalNumber = compact;
        }

        if (!DOMESTIC_MOBILE.matcher(nationalNumber).matches()) {
            throw invalidPakistaniMobile();
        }
        String localNumber = "0" + nationalNumber;
        String subscriberNumber = localNumber.substring(4);
        if (allDigitsMatch(subscriberNumber)) {
            throw new IllegalArgumentException("Enter a real mobile number, not a repeated-digit placeholder.");
        }
        return localNumber;
    }

    private static String normalizeInternationalNumber(String compact) {
        String e164 = compact.startsWith("00") ? "+" + compact.substring(2) : compact;
        if (!E164.matcher(e164).matches()) {
            throw new IllegalArgumentException("International contact number must be a valid E.164 number, such as +442079460958.");
        }
        return e164;
    }

    private static IllegalArgumentException invalidPakistaniMobile() {
        return new IllegalArgumentException(
                "Pakistani mobile numbers must have the 03XX-XXXXXXX structure.");
    }

    private static boolean allDigitsMatch(String value) {
        return value.chars().allMatch(digit -> digit == value.charAt(0));
    }
}
