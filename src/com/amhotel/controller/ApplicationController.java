package com.amhotel.controller;

import com.amhotel.exception.PersistenceException;
import com.amhotel.model.HotelState;
import com.amhotel.repository.AccountRepository;
import com.amhotel.repository.ApplicationLogRepository;
import com.amhotel.repository.ConsoleRepository;
import com.amhotel.repository.EncryptedHotelRepository;
import com.amhotel.repository.PerformanceRepository;
import com.amhotel.repository.ThemePreferenceRepository;
import com.amhotel.service.AccountService;
import com.amhotel.service.DeveloperConsoleService;
import com.amhotel.service.PerformanceService;
import com.amhotel.service.RegistrationResult;
import com.amhotel.service.Session;
import com.amhotel.service.ThemePreferenceService;
import com.amhotel.view.AuthenticationView;
import com.amhotel.view.DashboardView;
import com.amhotel.view.DeveloperConsoleView;
import com.amhotel.view.ReferralKeyNotice;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Opens authenticated sessions and coordinates the view with encrypted storage.
 */
public final class ApplicationController {
    private final Stage stage;
    private final AccountService accountService;
    private final EncryptedHotelRepository hotelRepository;
    private final Path dataDirectory;
    private final PerformanceService performanceService;
    private final DeveloperConsoleService developerConsole;
    private final ApplicationLogRepository applicationLog;
    private final ThemePreferenceService themePreferences;
    private Session session;
    private HotelState hotel;
    private String latestReferralKey;
    private boolean rolloverChecked;

    public ApplicationController(Stage stage) {
        this.stage = stage;
        Path userHome = Path.of(System.getProperty("user.home"));
        dataDirectory = userHome.resolve(".am-hotel-management-system");
        accountService = new AccountService(new AccountRepository(dataDirectory.resolve("accounts.properties")));
        hotelRepository = new EncryptedHotelRepository(dataDirectory.resolve("hotel-state.bin"));
        applicationLog = new ApplicationLogRepository(dataDirectory.resolve("logs"));
        applicationLog.beginSession();
        themePreferences = new ThemePreferenceService(
                new ThemePreferenceRepository(dataDirectory.resolve("user-preferences.properties")));
        performanceService = new PerformanceService(
                new PerformanceRepository(dataDirectory.resolve("user-performance.properties")),
                userHome.resolve("Documents"));
        Path consoleDirectory = userHome.resolve(".am-hotel-management-system-console");
        developerConsole = new DeveloperConsoleService(new ConsoleRepository(consoleDirectory),
                () -> session == null ? null : session.getUsername(),
                this::currentReferralKey,
                () -> accountService.isConfigured() && session == null,
                this::confirmReset,
                this::resetLocalData,
                this::developerStatus,
                this::recordAudit);
        stage.setTitle("AM Hotel Management System");
        stage.setResizable(true);
        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();
        stage.setMinWidth(Math.min(720, screenBounds.getWidth() * 0.85));
        stage.setMinHeight(Math.min(560, screenBounds.getHeight() * 0.85));
    }

    public void showAuthentication() {
        AuthenticationView view = new AuthenticationView(accountService,
                this::openSavedHotel, this::finishFirstSetup, this::confirmQuit);
        display(view, 1050, 760);
        if (!rolloverChecked) {
            rolloverChecked = true;
            try {
                Optional<YearMonth> rolledMonth = performanceService.processMonthRollover(
                        accountService.getAccountSummaries(), LocalDateTime.now());
                rolledMonth.ifPresent(month -> showMonthlyReportNotice(month));
            } catch (RuntimeException ex) {
                showError("The previous month's performance report could not be generated. "
                        + "Activity counts were not reset.", ex);
            }
        }
    }

    private void finishFirstSetup(RegistrationResult result) {
        HotelState initialState = new HotelState();
        byte[] key = result.session().copyDataKey();
        try {
            hotelRepository.save(initialState, key);
        } catch (RuntimeException ex) {
            String message = "Could not initialize the encrypted hotel file. The initial account was removed; "
                    + "you can retry first-time setup.";
            try {
                accountService.rollbackFirstAdministrator(result.session());
            } catch (RuntimeException rollbackFailure) {
                ex.addSuppressed(rollbackFailure);
                message = "Could not initialize the encrypted hotel file, and the initial account could not be "
                        + "removed. Manual repair is required before setup can be retried.";
            }
            result.session().close();
            showError(message, ex);
            return;
        } finally {
            Arrays.fill(key, (byte) 0);
        }
        latestReferralKey = result.referralKey();
        ReferralKeyNotice.show("Save your referral key", "Keep this key for future account creation",
                result.referralKey());
        try {
            openDashboard(result.session(), initialState);
        } catch (RuntimeException ex) {
            result.session().close();
            showError("The administrator account was created, but the dashboard could not be opened.", ex);
        }
    }

    private void openSavedHotel(Session authenticatedSession) {
        byte[] key = authenticatedSession.copyDataKey();
        try {
            if (!hotelRepository.exists()) {
                throw new PersistenceException("The encrypted hotel records are missing. They were not recreated automatically.");
            }
            HotelState loadedState = hotelRepository.load(key);
            openDashboard(authenticatedSession, loadedState);
        } catch (RuntimeException ex) {
            authenticatedSession.close();
            showError("Could not open the saved hotel records. No data was reset.", ex);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    private void openDashboard(Session activeSession, HotelState state) {
        DashboardView view = new DashboardView(state, activeSession, this::saveHotel, this::logOut,
                this::rotateReferralKey, this::recordActivity, performanceService,
                accountService::getAccountSummaries, accountService::authenticateAdministrator,
                this::recordAudit, themePreferences);
        applicationLog.appendAction(activeSession.getUsername(), "USER_SIGNED_IN",
                "Role " + activeSession.getRole().name());
        if (session != null) {
            session.close();
        }
        session = activeSession;
        hotel = state;
        display(view, 1200, 820);
    }

    private void recordAudit(String action, String details) {
        applicationLog.appendAction(session == null ? null : session.getUsername(), action, details);
    }

    private String developerStatus() {
        String identity = session == null ? "No user signed in"
                : "Signed in as " + session.getUsername() + " (" + session.getRole().name() + ")";
        long available = hotel == null ? 0
                : hotel.getRooms().stream().filter(room -> room.getStatus() == com.amhotel.model.RoomStatus.AVAILABLE)
                        .count();
        long occupied = hotel == null ? 0
                : hotel.getRooms().stream().filter(room -> room.getStatus() == com.amhotel.model.RoomStatus.OCCUPIED)
                        .count();
        long maintenance = hotel == null ? 0
                : hotel.getRooms().stream().filter(room -> room.getStatus() == com.amhotel.model.RoomStatus.MAINTENANCE)
                        .count();
        return identity + "\nRooms available: " + available + ", occupied: " + occupied
                + ", maintenance: " + maintenance + "\nApplication log: " + applicationLog.getActiveLogFile();
    }

    private String rotateReferralKey() {
        latestReferralKey = accountService.rotateReferralKey(session);
        return latestReferralKey;
    }

    private void recordActivity(PerformanceRepository.Action action) {
        performanceService.recordAction(session.getUsername(), action);
    }

    private String currentReferralKey() {
        if (session == null) {
            return null;
        }
        if (latestReferralKey != null) {
            return latestReferralKey;
        }
        return accountService.getCurrentReferralKey(session);
    }

    private void display(Node content, double width, double height) {
        StackPane root = new StackPane(content);
        DeveloperConsoleView consoleView = new DeveloperConsoleView(developerConsole);
        root.getChildren().add(consoleView);
        StackPane.setAlignment(consoleView, javafx.geometry.Pos.TOP_CENTER);
        Scene scene = new Scene(root, width, height);
        scene.addEventFilter(KeyEvent.KEY_TYPED, event -> {
            if (isDeveloperConsoleShortcut(event)) {
                if (!consoleView.isOpen()) {
                    consoleView.open();
                }
                event.consume();
            }
        });
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (consoleView.isOpen() && event.getCode() == KeyCode.ESCAPE) {
                consoleView.closeConsole();
                event.consume();
            } else if (!consoleView.isOpen() && isDeveloperConsoleShortcut(event)) {
                consoleView.open();
                event.consume();
            }
        });
        stage.setScene(scene);
        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();
        stage.setWidth(Math.max(stage.getMinWidth(), Math.min(width, screenBounds.getWidth() * 0.92)));
        stage.setHeight(Math.max(stage.getMinHeight(), Math.min(height, screenBounds.getHeight() * 0.92)));
        stage.show();
        stage.centerOnScreen();
        Platform.runLater(stage::centerOnScreen);
    }

    static boolean isDeveloperConsoleShortcut(KeyEvent event) {
        return "~".equals(event.getCharacter())
                || "~".equals(event.getText())
                || event.getCode() == KeyCode.DEAD_TILDE
                || event.getCode() == KeyCode.BACK_QUOTE && event.isShiftDown();
    }

    private boolean confirmReset() {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        ButtonType yes = new ButtonType("Yes");
        ButtonType no = new ButtonType("No");
        confirmation.setTitle("Reset application");
        confirmation.setHeaderText(null);
        confirmation.setContentText(
                "This wipes all data and resets the state of the application. Are you sure you want to proceed?");
        confirmation.getButtonTypes().setAll(yes, no);
        return confirmation.showAndWait().filter(button -> button == yes).isPresent();
    }

    private void confirmQuit() {
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        ButtonType quit = new ButtonType("Quit", ButtonBar.ButtonData.OK_DONE);
        ButtonType stay = new ButtonType("Stay", ButtonBar.ButtonData.CANCEL_CLOSE);
        confirmation.initOwner(stage);
        confirmation.setTitle("Quit application");
        confirmation.setHeaderText("Exit AM Hotel Management System?");
        confirmation.setContentText("You can sign in again the next time you open the application.");
        confirmation.getButtonTypes().setAll(quit, stay);
        if (confirmation.showAndWait().filter(button -> button == quit).isPresent()) {
            Platform.exit();
        }
    }

    private void resetLocalData() {
        List<String> recordNames = List.of(
                "accounts.properties",
                "hotel-state.bin",
                "user-performance.properties",
                "user-preferences.properties");
        performanceService.deleteGeneratedReports();
        try {
            if (Files.isDirectory(dataDirectory)) {
                try (DirectoryStream<Path> files = Files.newDirectoryStream(dataDirectory)) {
                    for (Path file : files) {
                        String name = file.getFileName().toString();
                        if (recordNames.stream().anyMatch(recordName ->
                                name.startsWith(recordName + ".") && name.endsWith(".tmp"))) {
                            Files.deleteIfExists(file);
                        }
                    }
                }
            }
            for (String recordName : recordNames) {
                Files.deleteIfExists(dataDirectory.resolve(recordName));
            }
        } catch (IOException ex) {
            throw new PersistenceException("The local application reset did not complete.", ex);
        }
        if (session != null) {
            session.close();
            session = null;
        }
        hotel = null;
        latestReferralKey = null;
        showAuthentication();
    }

    private void showMonthlyReportNotice(YearMonth month) {
        Alert notice = new Alert(Alert.AlertType.INFORMATION);
        notice.setTitle("Monthly report generated");
        notice.setHeaderText("The previous activity period has been finalized");
        notice.setContentText("The report for " + month + " was saved in Documents\\AM Reports. "
                + "Monthly activity counters have been reset.");
        notice.showAndWait();
    }

    private void saveHotel() {
        byte[] key = session.copyDataKey();
        try {
            hotelRepository.save(hotel, key);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    private void logOut() {
        try {
            saveHotel();
            applicationLog.appendAction(session.getUsername(), "USER_SIGNED_OUT", "User signed out");
        } catch (RuntimeException ex) {
            showError("Your latest changes could not be saved or logged, so you are still signed in.", ex);
            return;
        }
        if (session != null) {
            session.close();
            session = null;
        }
        hotel = null;
        showAuthentication();
    }

    private void showError(String message, Throwable cause) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("AM Hotel Management System");
        alert.setHeaderText(message);
        alert.setContentText(cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
        alert.showAndWait();
    }

    public void close() {
        if (session != null) {
            try {
                applicationLog.appendAction(session.getUsername(), "APPLICATION_CLOSED", "Application closed");
            } finally {
                session.close();
                session = null;
            }
        } else {
            applicationLog.appendAction(null, "APPLICATION_CLOSED", "Application closed");
        }
    }
}
