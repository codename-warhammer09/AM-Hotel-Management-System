package com.amhotel.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationLogRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void createsTimestampedSessionLogWithoutEntryLimitOrNumberedRollovers() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T00:00:00Z"), ZoneId.of("UTC"));
        ApplicationLogRepository repository = new ApplicationLogRepository(temporaryDirectory, clock);
        repository.beginSession();
        for (int index = 0; index < 105; index++) {
            repository.appendAction("frontdesk", "ROOM_UPDATED", "Room " + index);
        }

        List<String> fileNames;
        try (var files = Files.list(temporaryDirectory)) {
            fileNames = files.map(path -> path.getFileName().toString()).toList();
        }
        assertEquals(1, fileNames.size());
        assertTrue(fileNames.get(0).contains("2026-11-30_00-00-00"));
        List<String> lines = Files.readAllLines(repository.getActiveLogFile());
        assertEquals(106, lines.size());
        assertTrue(lines.get(1).contains("user=frontdesk"));
        assertTrue(lines.get(1).contains("action=ROOM_UPDATED"));
        assertEquals(String.join(System.lineSeparator(), lines) + System.lineSeparator(),
                repository.readActiveLog());
    }

    @Test
    void createsADistinctTimestampNameForEachLaunchEvenAtTheSameClockInstant() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T00:00:00Z"), ZoneId.of("UTC"));
        ApplicationLogRepository first = new ApplicationLogRepository(temporaryDirectory, clock);
        ApplicationLogRepository second = new ApplicationLogRepository(temporaryDirectory, clock);

        first.beginSession();
        second.beginSession();

        assertTrue(!first.getActiveLogFile().equals(second.getActiveLogFile()));
        try (var files = Files.list(temporaryDirectory)) {
            assertEquals(2, files.count());
        }
    }
}
