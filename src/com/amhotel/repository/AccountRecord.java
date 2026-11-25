package com.amhotel.repository;

import com.amhotel.model.UserRole;

/**
 * The minimum local account metadata needed to check a password and unwrap the data key.
 */
public final class AccountRecord {
    private final String username;
    private final UserRole role;
    private final byte[] passwordSalt;
    private final byte[] passwordVerifier;
    private final byte[] wrappedKeyIv;
    private final byte[] wrappedDataKey;

    public AccountRecord(String username, UserRole role, byte[] passwordSalt, byte[] passwordVerifier,
                         byte[] wrappedKeyIv, byte[] wrappedDataKey) {
        this.username = username;
        this.role = role;
        this.passwordSalt = passwordSalt.clone();
        this.passwordVerifier = passwordVerifier.clone();
        this.wrappedKeyIv = wrappedKeyIv.clone();
        this.wrappedDataKey = wrappedDataKey.clone();
    }

    public String getUsername() {
        return username;
    }

    public UserRole getRole() {
        return role;
    }

    public byte[] getPasswordSalt() {
        return passwordSalt.clone();
    }

    public byte[] getPasswordVerifier() {
        return passwordVerifier.clone();
    }

    public byte[] getWrappedKeyIv() {
        return wrappedKeyIv.clone();
    }

    public byte[] getWrappedDataKey() {
        return wrappedDataKey.clone();
    }
}
