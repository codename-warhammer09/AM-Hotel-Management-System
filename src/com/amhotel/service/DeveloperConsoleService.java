package com.amhotel.service;

import com.amhotel.repository.ConsoleRepository;
import com.amhotel.util.ApplicationVersion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Authenticates console access and executes the deliberately small command set. */
public final class DeveloperConsoleService {
    private final ConsoleRepository repository;
    private final Supplier<String> loggedInUsername;
    private final Supplier<String> referralKey;
    private final BooleanSupplier referralKeyExists;
    private final BooleanSupplier confirmReset;
    private final Runnable resetAction;
    private final Supplier<String> status;
    private final BiConsumer<String, String> applicationAudit;
    private final Clock clock;

    public DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                                   Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                                   BooleanSupplier confirmReset, Runnable resetAction) {
        this(repository, loggedInUsername, referralKey, referralKeyExists, confirmReset,
                resetAction, () -> "Application status is unavailable.", (action, details) -> { },
                Clock.systemDefaultZone());
    }

    public DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                                   Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                                   BooleanSupplier confirmReset, Runnable resetAction,
                                   Supplier<String> status) {
        this(repository, loggedInUsername, referralKey, referralKeyExists, confirmReset,
                resetAction, status, (action, details) -> { }, Clock.systemDefaultZone());
    }

    public DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                                   Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                                   BooleanSupplier confirmReset, Runnable resetAction,
                                   Supplier<String> status, BiConsumer<String, String> applicationAudit) {
        this(repository, loggedInUsername, referralKey, referralKeyExists, confirmReset,
                resetAction, status, applicationAudit, Clock.systemDefaultZone());
    }

    DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                             Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                             BooleanSupplier confirmReset, Runnable resetAction, Supplier<String> status,
                             BiConsumer<String, String> applicationAudit,
                             Clock clock) {
        this.repository = repository;
        this.loggedInUsername = loggedInUsername;
        this.referralKey = referralKey;
        this.referralKeyExists = referralKeyExists;
        this.confirmReset = confirmReset;
        this.resetAction = resetAction;
        this.status = status;
        this.applicationAudit = applicationAudit;
        this.clock = clock;
    }

    DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                             Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                             BooleanSupplier confirmReset, Runnable resetAction, Clock clock) {
        this(repository, loggedInUsername, referralKey, referralKeyExists, confirmReset,
                resetAction, () -> "Application status is unavailable.", (action, details) -> { }, clock);
    }

    public void open() {
        repository.beginLogSession();
    }

    public boolean authenticate(char[] passcode) {
        boolean accepted;
        try {
            accepted = repository.verifyDeveloperPassword(passcode);
        } finally {
            if (passcode != null) {
                Arrays.fill(passcode, '\0');
            }
        }
        log("auth", accepted ? "proceeded" : "aborted");
        return accepted;
    }

    public CommandResult execute(String enteredCommand) {
        String command = enteredCommand == null ? "" : enteredCommand.trim();
        if ("reset".equalsIgnoreCase(command)) {
            log("reset", "pending confirmation");
            boolean confirmed = confirmReset.getAsBoolean();
            log("reset", confirmed ? "proceeded" : "aborted");
            if (confirmed) {
                try {
                    resetAction.run();
                    return new CommandResult("Application data was reset.", false);
                } catch (RuntimeException ex) {
                    try {
                        log("reset", "failed");
                    } catch (RuntimeException loggingFailure) {
                        ex.addSuppressed(loggingFailure);
                    }
                    throw ex;
                }
            }
            return new CommandResult("Reset aborted.", false);
        }
        if ("refkey".equalsIgnoreCase(command)) {
            log("refkey", "pending");
            try {
                String currentKey = referralKey.get();
                if (!hasActiveUser()
                        && ((currentKey != null && !currentKey.isBlank()) || referralKeyExists.getAsBoolean())) {
                    log("refkey", "aborted");
                    return new CommandResult("Sign in to unlock the current referral key.", false);
                }
                if (currentKey != null && !currentKey.isBlank()) {
                    log("refkey", "proceeded");
                    return new CommandResult(currentKey, false);
                }
                if (referralKeyExists.getAsBoolean()) {
                    log("refkey", "aborted");
                    return new CommandResult("Sign in to unlock the current referral key.", false);
                }
                log("refkey", "no key");
                return new CommandResult("No Referral Key Active", false);
            } catch (RuntimeException ex) {
                try {
                    log("refkey", "aborted");
                } catch (RuntimeException loggingFailure) {
                    ex.addSuppressed(loggingFailure);
                }
                throw ex;
            }
        }
        if ("newpword".equalsIgnoreCase(command)) {
            log("newpword", "pending passcode");
            return new CommandResult("Enter a new developer passcode (at least 8 characters).", true);
        }
        if ("status".equalsIgnoreCase(command)) {
            if (!hasActiveUser()) {
                log("status", "aborted; sign-in required");
                return new CommandResult("Please sign in to a hotel account before running status.", false);
            }
            log("status", "proceeded");
            return new CommandResult(status.get(), false);
        }
        if ("help".equalsIgnoreCase(command)) {
            log("help", "proceeded");
            return new CommandResult(helpText(), false);
        }
        if ("version".equalsIgnoreCase(command)) {
            log("version", "proceeded");
            return new CommandResult("AM Hotel Management System v" + ApplicationVersion.current(), false);
        }
        if ("clear".equalsIgnoreCase(command)) {
            log("clear", "proceeded");
            return new CommandResult("", false, true);
        }

        log(command.isBlank() ? "(empty)" : command, "unknown");
        return new CommandResult("Unknown command. Type help to see available commands.", false);
    }

    private String helpText() {
        return "AM Hotel Management System v" + ApplicationVersion.current()
                + " - Developed by A.A. Mirza & Mirza Abdul Rafea - December 2026\n"
                + "Available commands:\n"
                + "  help      Show this command list and application information (no user login required).\n"
                + "  version   Show the current application version (no user login required).\n"
                + "  clear     Clear the console output (no user login required).\n"
                + "  status    Show signed-in user and hotel status (requires an active user login).\n"
                + "  refkey    Show the current referral key (sign in to unlock an active key).\n"
                + "  newpword  Change the developer passcode (no user login required).\n"
                + "  reset     Reset local application data after confirmation (no user login required).\n"
                + "Active user login required: status; refkey when an active key is available.\n"
                + "All commands require developer-console authentication.";
    }

    private boolean hasActiveUser() {
        String username = loggedInUsername.get();
        return username != null && !username.isBlank();
    }

    public void setNewPasscode(char[] passcode) {
        try {
            repository.setDeveloperPassword(passcode);
            log("newpword", "proceeded");
        } catch (RuntimeException ex) {
            try {
                log("newpword", "aborted");
            } catch (RuntimeException loggingFailure) {
                ex.addSuppressed(loggingFailure);
            }
            throw ex;
        } finally {
            if (passcode != null) {
                Arrays.fill(passcode, '\0');
            }
        }
    }

    public void cancelNewPasscode() {
        log("newpword", "aborted");
    }

    private void log(String command, String result) {
        String username = loggedInUsername.get();
        repository.appendIncident(command, result, username, LocalDateTime.now(clock));
        applicationAudit.accept("DEVELOPER_CONSOLE", command + " => " + result);
    }

    public record CommandResult(String output, boolean requestsNewPasscode, boolean clearsOutput) {
        public CommandResult(String output, boolean requestsNewPasscode) {
            this(output, requestsNewPasscode, false);
        }
    }
}
