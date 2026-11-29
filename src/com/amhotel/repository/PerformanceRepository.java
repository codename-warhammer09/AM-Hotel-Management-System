package com.amhotel.repository;

import com.amhotel.exception.PersistenceException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/** Stores only staff activity metadata so month-end reports can be prepared before login. */
public final class PerformanceRepository {
    private final Path stateFile;

    public PerformanceRepository(Path stateFile) {
        this.stateFile = stateFile;
    }

    public Data load() {
        if (!Files.exists(stateFile)) {
            return new Data(List.of(), null, null);
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(stateFile)) {
            properties.load(input);
            int count = Integer.parseInt(required(properties, "event.count"));
            if (count < 0 || count > 1_000_000) {
                throw new IllegalArgumentException("The saved activity count is invalid.");
            }
            List<Event> events = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                String prefix = "event." + index + ".";
                events.add(new Event(required(properties, prefix + "username"),
                        Action.valueOf(required(properties, prefix + "action")),
                        LocalDateTime.parse(required(properties, prefix + "time"))));
            }
            String latest = properties.getProperty("last.action");
            String reported = properties.getProperty("last.reported.month");
            return new Data(events, latest == null ? null : LocalDateTime.parse(latest),
                    reported == null ? null : YearMonth.parse(reported));
        } catch (IOException | IllegalArgumentException ex) {
            throw new PersistenceException("Could not read the local user activity records.", ex);
        }
    }

    public void save(Data data) {
        Properties properties = new Properties();
        properties.setProperty("event.count", Integer.toString(data.events().size()));
        for (int index = 0; index < data.events().size(); index++) {
            Event event = data.events().get(index);
            String prefix = "event." + index + ".";
            properties.setProperty(prefix + "username", event.username());
            properties.setProperty(prefix + "action", event.action().name());
            properties.setProperty(prefix + "time", event.occurredAt().toString());
        }
        if (data.lastActionAt() != null) {
            properties.setProperty("last.action", data.lastActionAt().toString());
        }
        if (data.lastReportedMonth() != null) {
            properties.setProperty("last.reported.month", data.lastReportedMonth().toString());
        }

        Path temporaryFile = stateFile.resolveSibling(stateFile.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            Files.createDirectories(stateFile.getParent());
            try (OutputStream output = Files.newOutputStream(temporaryFile)) {
                properties.store(output, "AM Hotel user performance activity");
            }
            replaceFile(temporaryFile, stateFile);
        } catch (IOException ex) {
            throw new PersistenceException("Could not save the local user activity records.", ex);
        } finally {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ex) {
                throw new PersistenceException("Could not clean up the temporary activity file.", ex);
            }
        }
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required activity setting is missing: " + key);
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

    public enum Action {
        CHECK_IN,
        INVOICE_GENERATED
    }

    public record Event(String username, Action action, LocalDateTime occurredAt) {
    }

    public record Data(List<Event> events, LocalDateTime lastActionAt, YearMonth lastReportedMonth) {
        public Data {
            events = List.copyOf(events);
        }
    }
}
