package com.amhotel.repository;

import com.amhotel.exception.PersistenceException;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Persists an unlimited, timestamped action trail for one application launch. */
public final class ApplicationLogRepository {
    private static final DateTimeFormatter FILE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSSSSSSSS");
    private static final DateTimeFormatter LOG_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path directory;
    private final Clock clock;
    private Path activeLogFile;

    public ApplicationLogRepository(Path directory) {
        this(directory, Clock.systemDefaultZone());
    }

    ApplicationLogRepository(Path directory, Clock clock) {
        this.directory = directory;
        this.clock = clock;
    }

    public void beginSession() {
        if (activeLogFile != null) {
            return;
        }
        LocalDateTime startedAt = LocalDateTime.now(clock);
        try {
            Files.createDirectories(directory);
        } catch (IOException ex) {
            throw new PersistenceException("Could not start the application action log.", ex);
        }
        LocalDateTime fileTime = startedAt;
        while (true) {
            Path logFile = directory.resolve("AMHM Application Log - " + FILE_TIME.format(fileTime) + ".txt");
            try {
                Files.writeString(logFile, formatEntry(startedAt, "-", "APPLICATION_STARTED", ""),
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                activeLogFile = logFile;
                return;
            } catch (FileAlreadyExistsException ex) {
                fileTime = fileTime.plusNanos(1);
            } catch (IOException ex) {
                throw new PersistenceException("Could not start the application action log.", ex);
            }
        }
    }

    public void appendAction(String username, String action, String details) {
        beginSession();
        try {
            Files.writeString(activeLogFile,
                    formatEntry(LocalDateTime.now(clock), username, action, details),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            throw new PersistenceException("Could not write the application action log.", ex);
        }
    }

    public Path getActiveLogFile() {
        return activeLogFile;
    }

    public String readActiveLog() {
        if (activeLogFile == null) {
            return "No application action log is available for this session.";
        }
        try {
            return Files.readString(activeLogFile, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new PersistenceException("Could not read the application action log.", ex);
        }
    }

    private static String formatEntry(LocalDateTime occurredAt, String username, String action, String details) {
        return "[" + LOG_TIME.format(occurredAt) + "] "
                + "user=" + clean(username) + " | action=" + clean(action)
                + " | details=" + clean(details) + System.lineSeparator();
    }

    private static String clean(String value) {
        return value == null || value.isBlank()
                ? "-" : value.replaceAll("[\\p{Cntrl}]", " ").trim();
    }
}
