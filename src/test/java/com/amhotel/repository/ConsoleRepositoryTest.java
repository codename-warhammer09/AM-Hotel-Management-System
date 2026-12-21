package com.amhotel.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void defaultAuthenticationIsCaseSensitiveAndReplacementIsHashed() throws Exception {
        ConsoleRepository repository = new ConsoleRepository(temporaryDirectory);
        assertFalse(repository.verifyDeveloperPassword("swordfish".toCharArray()));
        assertTrue(repository.verifyDeveloperPassword("Swordfish".toCharArray()));

        char[] replacement = "New-Dev-Pass-42".toCharArray();
        repository.setDeveloperPassword(replacement);
        Arrays.fill(replacement, '\0');

        assertFalse(repository.verifyDeveloperPassword("Swordfish".toCharArray()));
        assertTrue(repository.verifyDeveloperPassword("New-Dev-Pass-42".toCharArray()));
        assertFalse(Files.readString(temporaryDirectory.resolve("developer-password.properties"))
                .contains("New-Dev-Pass-42"));
    }

    @Test
    void auditLogsRollOverAfterOneHundredIncidents() throws Exception {
        ConsoleRepository repository = new ConsoleRepository(temporaryDirectory);
        LocalDateTime time = LocalDateTime.of(2026, 11, 30, 12, 0);

        for (int index = 0; index < 101; index++) {
            repository.appendIncident("refkey", "proceeded", "deskuser", time);
        }

        assertEquals(100, Files.readAllLines(temporaryDirectory.resolve("AMHM Console Log - [1].txt")).size());
        assertEquals(1, Files.readAllLines(temporaryDirectory.resolve("AMHM Console Log - [2].txt")).size());
        assertTrue(Files.readString(temporaryDirectory.resolve("AMHM Console Log - [1].txt"))
                .startsWith("[2026-11-30 12:00:00; Got from system] : refkey, proceeded, deskuser"));
        assertTrue(repository.readLatestIncidentLog().contains("refkey, proceeded, deskuser"));
    }
}
