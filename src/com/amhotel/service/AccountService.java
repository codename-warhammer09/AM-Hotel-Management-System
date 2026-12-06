package com.amhotel.service;

import com.amhotel.exception.AccountException;
import com.amhotel.model.UserRole;
import com.amhotel.repository.AccountRecord;
import com.amhotel.repository.AccountRegistry;
import com.amhotel.repository.AccountRepository;
import com.amhotel.repository.CryptoSupport;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
        byte[] displayKey = referralKey.getBytes(StandardCharsets.UTF_8);
        try {
            material = CryptoSupport.deriveMaterial(referralChars, salt);
            CryptoSupport.EncryptedValue wrappedKey = wrapKey(material, dataKey);
            CryptoSupport.EncryptedValue displayValue = CryptoSupport.encrypt(dataKey, displayKey);
            repository.save(registry.withReferralKey(salt, CryptoSupport.firstHalf(material),
                    wrappedKey.iv(), wrappedKey.cipherText(), displayValue.iv(), displayValue.cipherText()));
            return referralKey;
        } finally {
            Arrays.fill(referralChars, '\0');
            clear(material);
            clear(dataKey);
            clear(displayKey);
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
        byte[] displayKey = referralKey.getBytes(StandardCharsets.UTF_8);
        try {
            referralMaterial = CryptoSupport.deriveMaterial(referralChars, referralSalt);
            dataKey = CryptoSupport.newDataKey();
            CryptoSupport.EncryptedValue referralWrappedKey = wrapKey(referralMaterial, dataKey);
            CryptoSupport.EncryptedValue referralDisplayValue = CryptoSupport.encrypt(dataKey, displayKey);
            byte[] passwordSalt = CryptoSupport.newSalt();
            passwordMaterial = CryptoSupport.deriveMaterial(password, passwordSalt);
            CryptoSupport.EncryptedValue passwordWrappedKey = wrapKey(passwordMaterial, dataKey);
            AccountRecord firstAccount = new AccountRecord(username.trim(), UserRole.ADMINISTRATOR,
                    passwordSalt, CryptoSupport.firstHalf(passwordMaterial),
                    passwordWrappedKey.iv(), passwordWrappedKey.cipherText());
            AccountRegistry registry = new AccountRegistry(new ArrayList<>(java.util.List.of(firstAccount)),
                    referralSalt, CryptoSupport.firstHalf(referralMaterial),
                    referralWrappedKey.iv(), referralWrappedKey.cipherText(),
                    referralDisplayValue.iv(), referralDisplayValue.cipherText());
            repository.save(registry);
            return new RegistrationResult(new Session(username.trim(), UserRole.ADMINISTRATOR, dataKey), referralKey);
        } finally {
            clear(referralMaterial);
            clear(passwordMaterial);
            clear(dataKey);
            clear(displayKey);
            Arrays.fill(referralChars, '\0');
            Arrays.fill(password, '\0');
        }
    }

    public void rollbackFirstAdministrator(Session setupSession) {
        if (setupSession == null || setupSession.getRole() != UserRole.ADMINISTRATOR) {
            throw new AccountException("The initial administrator setup cannot be rolled back.");
        }
        AccountRegistry registry = repository.load();
        if (registry == null || registry.getAccounts().size() != 1) {
            throw new AccountException("The account registry changed; it was not removed.");
        }
        AccountRecord onlyAccount = registry.getAccounts().get(0);
        if (onlyAccount.getRole() != UserRole.ADMINISTRATOR
                || !onlyAccount.getUsername().equalsIgnoreCase(setupSession.getUsername())) {
            throw new AccountException("The account registry does not match the initial setup session.");
        }
        repository.delete();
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

    public boolean verifyAdministratorCredentials(String username, char[] password) {
        return authenticateAdministrator(username, password) != null;
    }

    public AdministratorApproval authenticateAdministrator(String username, char[] password) {
        Session verified = null;
        try {
            verified = login(username, password);
            return verified.getRole() == UserRole.ADMINISTRATOR
                    ? new AdministratorApproval(verified.getUsername()) : null;
        } catch (AccountException ex) {
            return null;
        } finally {
            if (verified != null) {
                verified.close();
            }
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }

    public static final class AdministratorApproval {
        private final String username;

        private AdministratorApproval(String username) {
            this.username = username;
        }

        public String getUsername() {
            return username;
        }
    }

    public String getCurrentReferralKey(Session activeSession) {
        if (activeSession == null) {
            return null;
        }
        AccountRegistry registry = repository.load();
        if (registry == null) {
            return null;
        }
        byte[] iv = registry.getReferralDisplayKeyIv();
        byte[] cipherText = registry.getReferralDisplayKeyCipherText();
        if (iv == null || cipherText == null) {
            return null;
        }
        byte[] dataKey = activeSession.copyDataKey();
        byte[] keyBytes = null;
        try {
            keyBytes = CryptoSupport.decrypt(dataKey, iv, cipherText);
            return new String(keyBytes, StandardCharsets.UTF_8);
        } finally {
            clear(dataKey);
            clear(keyBytes);
        }
    }

    public List<AccountSummary> getAccountSummaries() {
        AccountRegistry registry = repository.load();
        if (registry == null) {
            return List.of();
        }
        List<AccountRecord> accounts = registry.getAccounts();
        List<AccountSummary> summaries = new ArrayList<>(accounts.size());
        for (int index = 0; index < accounts.size(); index++) {
            AccountRecord account = accounts.get(index);
            summaries.add(new AccountSummary(index + 1, account.getUsername(), account.getRole()));
        }
        return List.copyOf(summaries);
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
