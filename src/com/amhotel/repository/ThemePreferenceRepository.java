package com.amhotel.repository;

import com.amhotel.exception.PersistenceException;
import com.amhotel.service.ThemePreferenceService.Theme;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.UUID;

/** Stores each local user's dashboard theme independently. */
public final class ThemePreferenceRepository {
    private final Path preferenceFile;

    public ThemePreferenceRepository(Path preferenceFile) {
        this.preferenceFile = preferenceFile;
    }

    public Theme load(String username) {
        Properties properties = loadProperties();
        String value = properties.getProperty(key(username));
        if (value == null) {
            return Theme.LIGHT;
        }
        try {
            return Theme.valueOf(value);
        } catch (IllegalArgumentException ex) {
            throw new PersistenceException("The saved dashboard theme is invalid.", ex);
        }
    }

    public void save(String username, Theme theme) {
        if (theme == null) {
            throw new IllegalArgumentException("Choose a dashboard theme.");
        }
        Properties properties = loadProperties();
        properties.setProperty(key(username), theme.name());
        Path temporaryFile = preferenceFile.resolveSibling(
                preferenceFile.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            Files.createDirectories(preferenceFile.getParent());
            try (OutputStream output = Files.newOutputStream(temporaryFile)) {
                properties.store(output, "AM Hotel dashboard preferences");
            }
            replaceFile(temporaryFile, preferenceFile);
        } catch (IOException ex) {
            throw new PersistenceException("Could not save dashboard preferences.", ex);
        } finally {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ex) {
                throw new PersistenceException("Could not clean up the temporary preferences file.", ex);
            }
        }
    }

    private Properties loadProperties() {
        Properties properties = new Properties();
        if (!Files.exists(preferenceFile)) {
            return properties;
        }
        try (InputStream input = Files.newInputStream(preferenceFile)) {
            properties.load(input);
            return properties;
        } catch (IOException ex) {
            throw new PersistenceException("Could not read dashboard preferences.", ex);
        }
    }

    private static String key(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("A signed-in username is required for dashboard preferences.");
        }
        return "theme." + username.trim();
    }

    private static void replaceFile(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
