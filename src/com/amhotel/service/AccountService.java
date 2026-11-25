package com.amhotel.service;

import com.amhotel.exception.AccountException;
import com.amhotel.model.UserRole;
import com.amhotel.repository.AccountRecord;
import com.amhotel.repository.AccountRegistry;
import com.amhotel.repository.AccountRepository;
import com.amhotel.repository.CryptoSupport;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Handles local signup and login without ever writing a plain-text password.
 *
 * <p>The shared referral key is intentionally a signup capability. Each account
 * also gets a password-protected copy of the hotel data key for later sign-in.</p>
 */
public final class AccountService {
    private final AccountRepository repository;

    public AccountService(AccountRepository repository) {
        this.repository = repository;
    }

    public boolean isConfigured() {
        return repository.exists();
    }

    public String rotateReferralKey(Session administrator) {
        if (administrator == null || administrator.getRole() != UserRole.ADMINISTRATOR) {
            throw new AccountException("Only an administrator can rotate the referral key.");
        }
        AccountRegistry registry = repository.load();
        if (registry == null) {
            throw new AccountException("There is no account registry to update.");
        }

        String referralKey = CryptoSupport.randomReferralKey();
        char[] referralChars = referralKey.toCharArray();
        byte[] salt = CryptoSupport.newSalt();
        byte[] material = null;
        byte[] dataKey = administrator.copyDataKey();
        try {
            material = CryptoSupport.deriveMaterial(referralChars, salt);
            CryptoSupport.EncryptedValue wrappedKey = wrapKey(material, dataKey);
            repository.save(registry.withReferralKey(salt, CryptoSupport.firstHalf(material),
                    wrappedKey.iv(), wrappedKey.cipherText()));
            return referralKey;
        } finally {
            Arrays.fill(referralChars, '\0');
            clear(material);
            clear(dataKey);
        }
    }

    public RegistrationResult createFirstAdministrator(String username, char[] password) {
        validateCredentials(username, password);
        if (repository.exists()) {
            Arrays.fill(password, '\0');
            throw new AccountException("The first administrator has already been created.");
        }

        String referralKey = CryptoSupport.randomReferralKey();
        byte[] referralSalt = CryptoSupport.newSalt();
        char[] referralChars = referralKey.toCharArray();
        byte[] referralMaterial = null;
        byte[] passwordMaterial = null;
        byte[] dataKey = null;
        try {
            referralMaterial = CryptoSupport.deriveMaterial(referralChars, referralSalt);
            dataKey = CryptoSupport.newDataKey();
            CryptoSupport.EncryptedValue referralWrappedKey = wrapKey(referralMaterial, dataKey);
            byte[] passwordSalt = CryptoSupport.newSalt();
            passwordMaterial = CryptoSupport.deriveMaterial(password, passwordSalt);
            CryptoSupport.EncryptedValue passwordWrappedKey = wrapKey(passwordMaterial, dataKey);
            AccountRecord firstAccount = new AccountRecord(username.trim(), UserRole.ADMINISTRATOR,
                    passwordSalt, CryptoSupport.firstHalf(passwordMaterial),
                    passwordWrappedKey.iv(), passwordWrappedKey.cipherText());
            AccountRegistry registry = new AccountRegistry(new ArrayList<>(java.util.List.of(firstAccount)),
                    referralSalt, CryptoSupport.firstHalf(referralMaterial),
                    referralWrappedKey.iv(), referralWrappedKey.cipherText());
            repository.save(registry);
            return new RegistrationResult(new Session(username.trim(), UserRole.ADMINISTRATOR, dataKey), referralKey);
        } finally {
            clear(referralMaterial);
            clear(passwordMaterial);
            clear(dataKey);
            Arrays.fill(referralChars, '\0');
            Arrays.fill(password, '\0');
        }
    }

    public Session register(String username, char[] password, String referralKey, UserRole role) {
        validateCredentials(username, password);
        if (role == null) {
            Arrays.fill(password, '\0');
            throw new AccountException("Choose an account role.");
        }
        AccountRegistry registry;
        try {
            registry = repository.load();
        } catch (RuntimeException ex) {
            Arrays.fill(password, '\0');
            throw ex;
        }
        if (registry == null) {
            Arrays.fill(password, '\0');
            throw new AccountException("Create the first administrator account before registering others.");
        }
        if (registry.findAccount(username.trim()) != null) {
            Arrays.fill(password, '\0');
            throw new AccountException("That username is already in use.");
        }

        char[] referralChars = referralKey == null ? new char[0] : referralKey.trim().toCharArray();
        byte[] referralMaterial = null;
        byte[] passwordMaterial = null;
        byte[] dataKey = null;
        try {
            referralMaterial = CryptoSupport.deriveMaterial(referralChars, registry.getReferralSalt());
            if (!CryptoSupport.matches(registry.getReferralVerifier(),
                    CryptoSupport.firstHalf(referralMaterial))) {
                throw new AccountException("The referral key is not valid.");
            }
            dataKey = unwrapKey(referralMaterial, registry.getReferralWrappedKeyIv(),
                    registry.getReferralWrappedDataKey());
            byte[] passwordSalt = CryptoSupport.newSalt();
            passwordMaterial = CryptoSupport.deriveMaterial(password, passwordSalt);
            CryptoSupport.EncryptedValue wrappedKey = wrapKey(passwordMaterial, dataKey);
            AccountRecord newAccount = new AccountRecord(username.trim(), role, passwordSalt,
                    CryptoSupport.firstHalf(passwordMaterial), wrappedKey.iv(), wrappedKey.cipherText());
            repository.save(registry.withAccount(newAccount));
            return new Session(username.trim(), role, dataKey);
        } finally {
            clear(referralMaterial);
            clear(passwordMaterial);
            clear(dataKey);
            Arrays.fill(referralChars, '\0');
            Arrays.fill(password, '\0');
        }
    }

    public Session login(String username, char[] password) {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            throw new AccountException("Enter your username and password.");
        }
        try {
            AccountRegistry registry = repository.load();
            if (registry == null) {
                throw new AccountException("No account has been created yet.");
            }
            AccountRecord account = registry.findAccount(username.trim());
            if (account == null) {
                throw new AccountException("Username or password is incorrect.");
            }
            byte[] material = CryptoSupport.deriveMaterial(password, account.getPasswordSalt());
            try {
                if (!CryptoSupport.matches(account.getPasswordVerifier(), CryptoSupport.firstHalf(material))) {
                    throw new AccountException("Username or password is incorrect.");
                }
                byte[] dataKey = unwrapKey(material, account.getWrappedKeyIv(), account.getWrappedDataKey());
                try {
                    return new Session(account.getUsername(), account.getRole(), dataKey);
                } finally {
                    clear(dataKey);
                }
            } finally {
                Arrays.fill(material, (byte) 0);
            }
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static void validateCredentials(String username, char[] password) {
        if (username == null || !username.trim().matches("[A-Za-z0-9._-]{3,32}")) {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            throw new AccountException("Username must be 3-32 letters, numbers, dots, dashes, or underscores.");
        }
        if (password == null || password.length < 8) {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            throw new AccountException("Password must contain at least 8 characters.");
        }
    }

    private static void clear(byte[] value) {
        if (value != null) {
            Arrays.fill(value, (byte) 0);
        }
    }

    private static CryptoSupport.EncryptedValue wrapKey(byte[] material, byte[] dataKey) {
        byte[] wrappingKey = CryptoSupport.secondHalf(material);
        try {
            return CryptoSupport.encrypt(wrappingKey, dataKey);
        } finally {
            clear(wrappingKey);
        }
    }

    private static byte[] unwrapKey(byte[] material, byte[] iv, byte[] wrappedKey) {
        byte[] wrappingKey = CryptoSupport.secondHalf(material);
        try {
            return CryptoSupport.decrypt(wrappingKey, iv, wrappedKey);
        } finally {
            clear(wrappingKey);
        }
    }
}
