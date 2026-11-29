package com.amhotel.service;

import com.amhotel.repository.ConsoleRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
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
    private final Clock clock;

    public DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                                   Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                                   BooleanSupplier confirmReset, Runnable resetAction) {
        this(repository, loggedInUsername, referralKey, referralKeyExists, confirmReset,
                resetAction, Clock.systemDefaultZone());
    }

    DeveloperConsoleService(ConsoleRepository repository, Supplier<String> loggedInUsername,
                             Supplier<String> referralKey, BooleanSupplier referralKeyExists,
                             BooleanSupplier confirmReset, Runnable resetAction, Clock clock) {
        this.repository = repository;
        this.loggedInUsername = loggedInUsername;
        this.referralKey = referralKey;
        this.referralKeyExists = referralKeyExists;
        this.confirmReset = confirmReset;
        this.resetAction = resetAction;
        this.clock = clock;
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

        log(command.isBlank() ? "(empty)" : command, "unknown");
        return new CommandResult("Unknown command. Available commands: reset, refkey, newpword.", false);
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
        repository.appendIncident(command, result, loggedInUsername.get(), LocalDateTime.now(clock));
    }

    public record CommandResult(String output, boolean requestsNewPasscode) {
    }
}
