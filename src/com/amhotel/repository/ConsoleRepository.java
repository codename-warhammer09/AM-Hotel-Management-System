package com.amhotel.repository;
// Relevant to the Developer Console.
import com.amhotel.exception.PersistenceException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Persists developer authentication and rolls the audit trail every 100 entries. */
public final class ConsoleRepository {
    private static final String DEFAULT_PASSWORD = "Swordfish";
    private static final int MAX_LOG_ENTRIES = 100;
    private static final Pattern LOG_NAME = Pattern.compile("AMHM Console Log - \\[(\\d+)]\\.txt");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Path directory;
    private final Path passwordFile;
    private Integer activeLogNumber;

    public ConsoleRepository(Path directory) {
        this.directory = directory;
        this.passwordFile = directory.resolve("developer-password.properties");
    }

    public void beginLogSession() {
        if (activeLogNumber != null) {
            return;
        }
        try {
            Files.createDirectories(directory);
            int maximum = 0;
            try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
                for (Path file : files) {
                    Matcher matcher = LOG_NAME.matcher(file.getFileName().toString());
                    if (matcher.matches() && Files.isRegularFile(file)) {
                        maximum = Math.max(maximum, Integer.parseInt(matcher.group(1)));
                    }
                }
            }
            activeLogNumber = Math.max(1, maximum);
        } catch (IOException | NumberFormatException ex) {
            throw new PersistenceException("Could not locate the developer console audit log.", ex);
        }
    }

    public boolean verifyDeveloperPassword(char[] password) {
        if (!Files.exists(passwordFile)) {
            char[] defaultPassword = DEFAULT_PASSWORD.toCharArray();
            try {
                return Arrays.equals(password, defaultPassword);
            } finally {
                Arrays.fill(defaultPassword, '\0');
            }
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(passwordFile)) {
            properties.load(input);
            byte[] salt = Base64.getDecoder().decode(required(properties, "password.salt"));
            byte[] expected = Base64.getDecoder().decode(required(properties, "password.verifier"));
            byte[] material = null;
            byte[] actual = null;
            try {
                material = CryptoSupport.deriveMaterial(password, salt);
                actual = CryptoSupport.firstHalf(material);
                return CryptoSupport.matches(expected, actual);
            } finally {
                if (material != null) {
                    Arrays.fill(material, (byte) 0);
                }
                if (actual != null) {
                    Arrays.fill(actual, (byte) 0);
                }
                Arrays.fill(expected, (byte) 0);
                Arrays.fill(salt, (byte) 0);
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw new PersistenceException("Could not read the developer console passcode.", ex);
        }
    }

    public void setDeveloperPassword(char[] password) {
        if (password == null || password.length < 8) {
            throw new IllegalArgumentException("The developer passcode must contain at least 8 characters.");
        }
        byte[] salt = CryptoSupport.newSalt();
        byte[] material = null;
        Properties properties = new Properties();
        properties.setProperty("password.salt", Base64.getEncoder().encodeToString(salt));
        Path temporaryFile = passwordFile.resolveSibling(passwordFile.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            material = CryptoSupport.deriveMaterial(password, salt);
            byte[] verifier = CryptoSupport.firstHalf(material);
            try {
                properties.setProperty("password.verifier", Base64.getEncoder().encodeToString(verifier));
            } finally {
                Arrays.fill(verifier, (byte) 0);
            }
            Files.createDirectories(directory);
            try (OutputStream output = Files.newOutputStream(temporaryFile)) {
                properties.store(output, "AM Hotel developer passcode verifier");
            }
            replaceFile(temporaryFile, passwordFile);
        } catch (IOException ex) {
            throw new PersistenceException("Could not save the developer console passcode.", ex);
        } finally {
            Arrays.fill(salt, (byte) 0);
            if (material != null) {
                Arrays.fill(material, (byte) 0);
            }
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ex) {
                throw new PersistenceException("Could not clean up the temporary passcode file.", ex);
            }
        }
    }

    public void appendIncident(String command, String result, String username, LocalDateTime occurredAt) {
        beginLogSession();
        try {
            Path activeFile = logFile(activeLogNumber);
            if (Files.exists(activeFile) && countLines(activeFile) >= MAX_LOG_ENTRIES) {
                activeLogNumber++;
                activeFile = logFile(activeLogNumber);
            }
            String safeCommand = clean(command);
            String safeResult = clean(result);
            String safeUsername = username == null || username.isBlank() ? "-" : clean(username);
            String line = "[" + LOG_TIME.format(occurredAt) + "; Got from system] : "
                    + safeCommand + ", " + safeResult + ", " + safeUsername + System.lineSeparator();
            Files.writeString(activeFile, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            throw new PersistenceException("Could not write the developer console audit log.", ex);
        }
    }

    public String readLatestIncidentLog() {
        if (!Files.isDirectory(directory)) {
            return "No console incident log is available.";
        }
        int latestLogNumber = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
            for (Path file : files) {
                Matcher matcher = LOG_NAME.matcher(file.getFileName().toString());
                if (matcher.matches() && Files.isRegularFile(file)) {
                    latestLogNumber = Math.max(latestLogNumber, Integer.parseInt(matcher.group(1)));
                }
            }
            if (latestLogNumber == 0) {
                return "No console incident log is available.";
            }
            return Files.readString(logFile(latestLogNumber), StandardCharsets.UTF_8);
        } catch (IOException | NumberFormatException ex) {
            throw new PersistenceException("Could not read the developer console audit log.", ex);
        }
    }

    private static long countLines(Path file) throws IOException {
        try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
            return lines.count();
        }
    }

    private Path logFile(int number) {
        return directory.resolve("AMHM Console Log - [" + number + "].txt");
    }

    private static String clean(String value) {
        String cleaned = value == null ? "" : value.replaceAll("[\\p{Cntrl}]", " ").trim();
        return cleaned.length() > 80 ? cleaned.substring(0, 80) : cleaned;
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required passcode setting is missing: " + key);
        }
        return value;
    }

    private static void replaceFile(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
