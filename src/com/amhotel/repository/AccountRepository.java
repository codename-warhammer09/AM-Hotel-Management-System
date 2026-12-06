package com.amhotel.repository;

import com.amhotel.exception.PersistenceException;
import com.amhotel.model.UserRole;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/**
 * Reads and atomically replaces the small local account registry.
 */
public final class AccountRepository {
    private final Path registryFile;

    public AccountRepository(Path registryFile) {
        this.registryFile = registryFile;
    }

    public boolean exists() {
        return Files.exists(registryFile);
    }

    public AccountRegistry load() {
        if (!exists()) {
            return null;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(registryFile)) {
            properties.load(input);
            int count = Integer.parseInt(required(properties, "account.count"));
            if (count < 1 || count > 10_000) {
                throw new IllegalArgumentException("The saved account count is invalid.");
            }
            List<AccountRecord> accounts = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                String prefix = "account." + index + ".";
                accounts.add(new AccountRecord(
                        required(properties, prefix + "username"),
                        UserRole.valueOf(required(properties, prefix + "role")),
                        decode(properties, prefix + "salt"),
                        decode(properties, prefix + "verifier"),
                        decode(properties, prefix + "key.iv"),
                        decode(properties, prefix + "key.data")));
            }
            byte[] displayKeyIv = optionalDecode(properties, "referral.display.iv");
            byte[] displayKeyCipherText = optionalDecode(properties, "referral.display.data");
            if ((displayKeyIv == null) != (displayKeyCipherText == null)) {
                throw new IllegalArgumentException("The saved referral-key display value is incomplete.");
            }
            return new AccountRegistry(accounts,
                    decode(properties, "referral.salt"),
                    decode(properties, "referral.verifier"),
                    decode(properties, "referral.key.iv"),
                    decode(properties, "referral.key.data"),
                    displayKeyIv,
                    displayKeyCipherText);
        } catch (IOException | IllegalArgumentException ex) {
            throw new PersistenceException("Could not read the local account registry.", ex);
        }
    }

    public void save(AccountRegistry registry) {
        Properties properties = new Properties();
        List<AccountRecord> accounts = registry.getAccounts();
        properties.setProperty("account.count", Integer.toString(accounts.size()));
        for (int index = 0; index < accounts.size(); index++) {
            AccountRecord account = accounts.get(index);
            String prefix = "account." + index + ".";
            properties.setProperty(prefix + "username", account.getUsername());
            properties.setProperty(prefix + "role", account.getRole().name());
            properties.setProperty(prefix + "salt", encode(account.getPasswordSalt()));
            properties.setProperty(prefix + "verifier", encode(account.getPasswordVerifier()));
            properties.setProperty(prefix + "key.iv", encode(account.getWrappedKeyIv()));
            properties.setProperty(prefix + "key.data", encode(account.getWrappedDataKey()));
        }
        properties.setProperty("referral.salt", encode(registry.getReferralSalt()));
        properties.setProperty("referral.verifier", encode(registry.getReferralVerifier()));
        properties.setProperty("referral.key.iv", encode(registry.getReferralWrappedKeyIv()));
        properties.setProperty("referral.key.data", encode(registry.getReferralWrappedDataKey()));
        byte[] displayKeyIv = registry.getReferralDisplayKeyIv();
        byte[] displayKeyCipherText = registry.getReferralDisplayKeyCipherText();
        if (displayKeyIv != null && displayKeyCipherText != null) {
            properties.setProperty("referral.display.iv", encode(displayKeyIv));
            properties.setProperty("referral.display.data", encode(displayKeyCipherText));
        }

        Path temporaryFile = registryFile.resolveSibling(registryFile.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            Files.createDirectories(registryFile.getParent());
            try (OutputStream output = Files.newOutputStream(temporaryFile)) {
                properties.store(output, "AM Hotel local account registry");
            }
            replaceFile(temporaryFile, registryFile);
        } catch (IOException ex) {
            throw new PersistenceException("Could not save the local account registry.", ex);
        } finally {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ex) {
                throw new PersistenceException("Could not clean up the temporary account file.", ex);
            }
        }
    }

    public void delete() {
        try {
            Files.deleteIfExists(registryFile);
        } catch (IOException ex) {
            throw new PersistenceException("Could not remove the local account registry.", ex);
        }
    }

    private static void replaceFile(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required account setting is missing: " + key);
        }
        return value;
    }

    private static byte[] decode(Properties properties, String key) {
        return Base64.getDecoder().decode(required(properties, key));
    }

    private static byte[] optionalDecode(Properties properties, String key) {
        String value = properties.getProperty(key);
        return value == null ? null : Base64.getDecoder().decode(value);
    }

    private static String encode(byte[] value) {
        return Base64.getEncoder().encodeToString(value);
    }
}
