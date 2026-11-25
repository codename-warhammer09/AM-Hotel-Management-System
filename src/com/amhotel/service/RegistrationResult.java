package com.amhotel.service;

/** The first setup session and the newly generated key that must be shown once. */
public record RegistrationResult(Session session, String referralKey) {
}
