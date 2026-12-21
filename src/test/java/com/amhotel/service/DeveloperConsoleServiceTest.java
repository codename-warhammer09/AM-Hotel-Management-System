package com.amhotel.service;

import com.amhotel.model.UserRole;
import com.amhotel.repository.ConsoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        DeveloperConsoleService service = new DeveloperConsoleService(repository, () -> "frontdesk",
                () -> "ABC123", () -> true, () -> false, () -> { },
                Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC));

        service.open();
        assertTrue(service.authenticate("Swordfish".toCharArray()));
        assertTrue(service.execute("refkey").output().contains("ABC123"));
        assertTrue(service.execute("unlisted").output().contains("Unknown command"));
        String log = Files.readString(consoleDirectory.resolve("AMHM Console Log - [1].txt"));
        assertTrue(log.contains("auth, proceeded, frontdesk"));
        assertTrue(log.contains("refkey, proceeded, frontdesk"));
        assertTrue(log.contains("unlisted, unknown, frontdesk"));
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

    @Test
    void statusRequiresAnActiveUserLogin() {
        AtomicReference<String> username = new AtomicReference<>();
        AtomicBoolean statusRequested = new AtomicBoolean();
        DeveloperConsoleService service = new DeveloperConsoleService(new ConsoleRepository(
                temporaryDirectory.resolve("console")), username::get, () -> null, () -> false,
                () -> false, () -> { }, () -> {
                    statusRequested.set(true);
                    return "Rooms available: 42";
                });

        assertTrue(service.execute("status").output().contains("Please sign in"));
        assertFalse(statusRequested.get());

        username.set("frontdesk");
        assertTrue(service.execute("status").output().contains("Rooms available: 42"));
        assertTrue(statusRequested.get());
    }

    @Test
    void consolelogShowsTheLatestIncidentFileWithoutAHotelLogin() {
        Path consoleDirectory = temporaryDirectory.resolve("console");
        DeveloperConsoleService service = new DeveloperConsoleService(
                new ConsoleRepository(consoleDirectory), () -> null, () -> null, () -> false,
                () -> false, () -> { }, () -> "status", (action, details) -> { },
                () -> null, () -> "unavailable");
        service.open();
        assertTrue(service.authenticate("Swordfish".toCharArray()));

        String output = service.execute("consolelog").output();

        assertTrue(output.startsWith("Latest console incident log:"));
        assertTrue(output.contains("auth, proceeded, -"));
        assertTrue(output.contains("consolelog, pending, -"));
    }

    @Test
    void actionlogRequiresAnActiveAdministratorAndReadsOnlyAfterAuthorization() {
        AtomicReference<String> username = new AtomicReference<>();
        AtomicReference<UserRole> role = new AtomicReference<>();
        AtomicInteger reads = new AtomicInteger();
        DeveloperConsoleService service = new DeveloperConsoleService(new ConsoleRepository(
                temporaryDirectory.resolve("console")), username::get, () -> null, () -> false,
                () -> false, () -> { }, () -> "status", (action, details) -> { },
                role::get, () -> {
                    reads.incrementAndGet();
                    return "action log contents";
                });

        assertTrue(service.execute("actionlog").output().contains("administrator account"));
        assertEquals(0, reads.get());

        role.set(UserRole.ADMINISTRATOR);
        assertTrue(service.execute("actionlog").output().contains("administrator account"));
        assertEquals(0, reads.get());

        username.set("frontdesk");
        role.set(UserRole.RECEPTIONIST);
        assertTrue(service.execute("actionlog").output().contains("administrator account"));
        assertEquals(0, reads.get());

        role.set(UserRole.ADMINISTRATOR);
        String output = service.execute("actionlog").output();
        assertTrue(output.contains("Current application action log:"));
        assertTrue(output.contains("action log contents"));
        assertEquals(1, reads.get());
    }

    @Test
    void refkeyRequiresSignInBeforeRevealingAnActiveKey() {
        AtomicReference<String> username = new AtomicReference<>();
        DeveloperConsoleService service = new DeveloperConsoleService(new ConsoleRepository(
                temporaryDirectory.resolve("console")), username::get, () -> "ABC123", () -> true,
                () -> false, () -> { });

        assertTrue(service.execute("refkey").output().contains("Sign in"));
        username.set("frontdesk");
        assertTrue(service.execute("refkey").output().contains("ABC123"));
    }

    @Test
    void helpAndVersionUseTheCanonicalVersionAndDescribeLoginRequirements() {
        DeveloperConsoleService service = new DeveloperConsoleService(new ConsoleRepository(
                temporaryDirectory.resolve("console")), () -> null, () -> null, () -> false,
                () -> false, () -> { });

        String version = service.execute("version").output();
        String help = service.execute("help").output();

        assertTrue(version.startsWith("AM Hotel Management System v"));
        assertTrue(help.startsWith(version + " - Developed by A.A. Mirza & Mirza Abdul Rafea - December 2026"));
        assertTrue(help.contains("status    Show signed-in user and hotel status (requires an active user login)."));
        assertTrue(help.contains("consolelog Show the latest console incident log (no hotel login required)."));
        assertTrue(help.contains("actionlog Show the current application action log (requires a signed-in administrator)."));
        assertTrue(help.contains("help      Show this command list and application information (no user login required)."));
        assertTrue(help.contains(
                "Active user login required: status; refkey when an active key is available; actionlog (administrator)."));
        assertTrue(service.execute("clear").clearsOutput());
    }
}
