package com.amhotel.controller;

import com.amhotel.exception.PersistenceException;
import com.amhotel.model.HotelState;
import com.amhotel.repository.AccountRepository;
import com.amhotel.repository.EncryptedHotelRepository;
import com.amhotel.service.AccountService;
import com.amhotel.service.RegistrationResult;
import com.amhotel.service.Session;
import com.amhotel.view.AuthenticationView;
import com.amhotel.view.DashboardView;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.Arrays;

/**
 * Opens authenticated sessions and coordinates the view with encrypted storage.
 */
public final class ApplicationController {
    private final Stage stage;
    private final AccountService accountService;
    private final EncryptedHotelRepository hotelRepository;
    private Session session;
    private HotelState hotel;

    public ApplicationController(Stage stage) {
        this.stage = stage;
        Path dataDirectory = Path.of(System.getProperty("user.home"), ".am-hotel-management-system");
        accountService = new AccountService(new AccountRepository(dataDirectory.resolve("accounts.properties")));
        hotelRepository = new EncryptedHotelRepository(dataDirectory.resolve("hotel-state.bin"));
        stage.setTitle("AM Hotel Management System");
        stage.setMinWidth(980);
        stage.setMinHeight(720);
    }

    public void showAuthentication() {
        AuthenticationView view = new AuthenticationView(accountService,
                this::openSavedHotel, this::finishFirstSetup);
        stage.setScene(new Scene(view, 1050, 760));
        stage.show();
    }

    private void finishFirstSetup(RegistrationResult result) {
        HotelState initialState = new HotelState();
        byte[] key = result.session().copyDataKey();
        try {
            hotelRepository.save(initialState, key);
        } catch (RuntimeException ex) {
            result.session().close();
            showError("The administrator account was created, but the encrypted hotel file could not be initialized. "
                    + "The setup error must be fixed before signing in.", ex);
            return;
        } finally {
            Arrays.fill(key, (byte) 0);
        }
        Alert keyNotice = new Alert(Alert.AlertType.INFORMATION);
        keyNotice.setTitle("Save your referral key");
        keyNotice.setHeaderText("Keep this key for future account creation");
        keyNotice.setContentText("Referral key: " + result.referralKey()
                + "\n\nThis reusable key lets its holder create an account and choose either role, including administrator. "
                + "Share it only with people you trust. It is shown only during this setup.");
        keyNotice.showAndWait();
        openDashboard(result.session(), initialState);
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
        if (session != null) {
            session.close();
        }
        session = activeSession;
        hotel = state;
        DashboardView view = new DashboardView(hotel, session, this::saveHotel, this::logOut,
                () -> accountService.rotateReferralKey(session));
        stage.setScene(new Scene(view, 1200, 820));
        stage.show();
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
        } catch (RuntimeException ex) {
            showError("Your latest hotel changes could not be saved, so you are still signed in.", ex);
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
            session.close();
            session = null;
        }
    }
}
