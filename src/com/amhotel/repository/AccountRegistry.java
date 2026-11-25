package com.amhotel.repository;

import java.util.ArrayList;
import java.util.List;

/**
 * Account metadata plus the one-time setup's reusable referral-key verifier.
 */
public final class AccountRegistry {
    private final List<AccountRecord> accounts;
    private final byte[] referralSalt;
    private final byte[] referralVerifier;
    private final byte[] referralWrappedKeyIv;
    private final byte[] referralWrappedDataKey;

    public AccountRegistry(List<AccountRecord> accounts, byte[] referralSalt, byte[] referralVerifier,
                           byte[] referralWrappedKeyIv, byte[] referralWrappedDataKey) {
        this.accounts = new ArrayList<>(accounts);
        this.referralSalt = referralSalt.clone();
        this.referralVerifier = referralVerifier.clone();
        this.referralWrappedKeyIv = referralWrappedKeyIv.clone();
        this.referralWrappedDataKey = referralWrappedDataKey.clone();
    }

    public List<AccountRecord> getAccounts() {
        return List.copyOf(accounts);
    }

    public byte[] getReferralSalt() {
        return referralSalt.clone();
    }

    public byte[] getReferralVerifier() {
        return referralVerifier.clone();
    }

    public byte[] getReferralWrappedKeyIv() {
        return referralWrappedKeyIv.clone();
    }

    public byte[] getReferralWrappedDataKey() {
        return referralWrappedDataKey.clone();
    }

    public AccountRecord findAccount(String username) {
        return accounts.stream()
                .filter(account -> account.getUsername().equalsIgnoreCase(username))
                .findFirst()
                .orElse(null);
    }

    public AccountRegistry withAccount(AccountRecord account) {
        List<AccountRecord> updated = new ArrayList<>(accounts);
        updated.add(account);
        return new AccountRegistry(updated, referralSalt, referralVerifier,
                referralWrappedKeyIv, referralWrappedDataKey);
    }

    public AccountRegistry withReferralKey(byte[] salt, byte[] verifier, byte[] wrappedKeyIv,
                                           byte[] wrappedDataKey) {
        return new AccountRegistry(accounts, salt, verifier, wrappedKeyIv, wrappedDataKey);
    }
}
