package com.amhotel.service;

import com.amhotel.repository.ConsoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeveloperConsoleServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void resetIsAuditedBeforeExecutionAndNoChoiceIsLoggedAsAborted() throws Exception {
        Path consoleDirectory = temporaryDirectory.resolve("console");
        ConsoleRepository repository = new ConsoleRepository(consoleDirectory);
        AtomicBoolean confirm = new AtomicBoolean(false);
        AtomicBoolean resetRan = new AtomicBoolean(false);
        DeveloperConsoleService service = new DeveloperConsoleService(repository, () -> "frontdesk",
                () -> null, () -> false, confirm::get, () -> {
                    try {
                        assertTrue(Files.readString(consoleDirectory.resolve("AMHM Console Log - [1].txt"))
                                .contains("reset, proceeded, frontdesk"));
                    } catch (Exception ex) {
                        throw new IllegalStateException(ex);
                    }
                    resetRan.set(true);
                }, Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC));
        service.open();

        service.execute("Reset");
        assertFalse(resetRan.get());
        confirm.set(true);
        service.execute("reset");

        String log = Files.readString(consoleDirectory.resolve("AMHM Console Log - [1].txt"));
        assertTrue(log.contains("reset, aborted, frontdesk"));
        assertTrue(log.contains("reset, proceeded, frontdesk"));
        assertTrue(resetRan.get());
    }

    @Test
    void refkeyAndUnknownCommandsProduceVisibleResultsAndAuditEntries() throws Exception {
        Path consoleDirectory = temporaryDirectory.resolve("console");
        ConsoleRepository repository = new ConsoleRepository(consoleDirectory);
        DeveloperConsoleService service = new DeveloperConsoleService(repository, () -> null,
                () -> "ABC123", () -> true, () -> false, () -> { },
                Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC));

        service.open();
        assertTrue(service.authenticate("Swordfish".toCharArray()));
        assertTrue(service.execute("refkey").output().contains("ABC123"));
        assertTrue(service.execute("unlisted").output().contains("Unknown command"));
        String log = Files.readString(consoleDirectory.resolve("AMHM Console Log - [1].txt"));
        assertTrue(log.contains("auth, proceeded, -"));
        assertTrue(log.contains("refkey, proceeded, -"));
        assertTrue(log.contains("unlisted, unknown, -"));
    }

    @Test
    void newpwordReplacesTheDefaultAndNeverWritesThePasscodeToTheAuditLog() throws Exception {
        Path consoleDirectory = temporaryDirectory.resolve("console");
        ConsoleRepository repository = new ConsoleRepository(consoleDirectory);
        DeveloperConsoleService service = new DeveloperConsoleService(repository, () -> null,
                () -> null, () -> false, () -> false, () -> { });

        service.open();
        assertTrue(service.authenticate("Swordfish".toCharArray()));
        assertTrue(service.execute("newpword").requestsNewPasscode());
        service.setNewPasscode("Another-Dev-Pass-58".toCharArray());

        assertFalse(repository.verifyDeveloperPassword("Swordfish".toCharArray()));
        assertTrue(repository.verifyDeveloperPassword("Another-Dev-Pass-58".toCharArray()));
        String auditLog = Files.readString(consoleDirectory.resolve("AMHM Console Log - [1].txt"));
        assertTrue(auditLog.contains("newpword, pending passcode"));
        assertTrue(auditLog.contains("newpword, proceeded"));
        assertFalse(auditLog.contains("Another-Dev-Pass-58"));
    }

    @Test
    void statusCommandReturnsApplicationStatusAndIsAudited() throws Exception {
        Path consoleDirectory = temporaryDirectory.resolve("console");
        ArrayList<String> applicationAudit = new ArrayList<>();
        DeveloperConsoleService service = new DeveloperConsoleService(new ConsoleRepository(consoleDirectory),
                () -> "frontdesk", () -> null, () -> false, () -> false, () -> { },
                () -> "Rooms available: 42",
                (action, details) -> applicationAudit.add(action + ": " + details));

        assertTrue(service.execute("status").output().contains("Rooms available: 42"));
        assertTrue(Files.readString(consoleDirectory.resolve("AMHM Console Log - [1].txt"))
                .contains("status, proceeded, frontdesk"));
        assertTrue(applicationAudit.contains("DEVELOPER_CONSOLE: status => proceeded"));
    }
}
