package com.amhotel.view;

import com.amhotel.service.AccountService;
import com.amhotel.service.RegistrationResult;
import com.amhotel.service.Session;
import com.amhotel.model.UserRole;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * First-run setup, sign-in, and self-service registration screens.
 */
public final class AuthenticationView extends BorderPane {
    private final AccountService accounts;
    private final Consumer<Session> onLogin;
    private final Consumer<RegistrationResult> onFirstSetup;

    public AuthenticationView(AccountService accounts, Consumer<Session> onLogin,
                              Consumer<RegistrationResult> onFirstSetup) {
        this.accounts = accounts;
        this.onLogin = onLogin;
        this.onFirstSetup = onFirstSetup;
        setPadding(new Insets(36));
        setStyle("-fx-background-color: #f3f5f8;");

        Label title = new Label("AM HOTEL MANAGEMENT SYSTEM");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #17324d;");
        Label subtitle = new Label("A shared desk for the front office and hotel administration");
        subtitle.setStyle("-fx-font-size: 14px; -fx-text-fill: #526579;");
        VBox heading = new VBox(8, BrandLogo.create(270), title, subtitle);
        heading.setAlignment(Pos.CENTER);
        heading.setPadding(new Insets(0, 0, 20, 0));
        setTop(heading);

        if (accounts.isConfigured()) {
            setCenter(buildAccountTabs());
        } else {
            setCenter(buildFirstAdministratorForm());
        }
    }

    private TabPane buildAccountTabs() {
        TabPane tabs = new TabPane();
        Tab signIn = new Tab("Sign In", buildSignInForm());
        signIn.setClosable(false);
        Tab createAccount = new Tab("Create Account", buildRegistrationForm());
        createAccount.setClosable(false);
        tabs.getTabs().setAll(signIn, createAccount);
        tabs.setMaxWidth(520);
        return tabs;
    }

    private VBox buildFirstAdministratorForm() {
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        PasswordField confirmPassword = new PasswordField();
        Label message = statusLabel();
        GridPane fields = fields(
                new String[]{"Administrator username", "Password (at least 8 characters)", "Confirm password"},
                new javafx.scene.Node[]{username, password, confirmPassword});
        Button create = primaryButton("Create first administrator");
        create.setOnAction(event -> {
            if (!password.getText().equals(confirmPassword.getText())) {
                message.setText("The two passwords do not match.");
                return;
            }
            char[] secret = password.getText().toCharArray();
            try {
                onFirstSetup.accept(accounts.createFirstAdministrator(username.getText(), secret));
                password.clear();
                confirmPassword.clear();
            } catch (RuntimeException ex) {
                Arrays.fill(secret, '\0');
                message.setText(ex.getMessage());
            }
        });
        Label note = new Label("The first account is the initial administrator. A reusable referral key will be generated "
                + "after setup; anyone holding it can create an account and select either role.");
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: #526579;");
        VBox form = new VBox(16, fields, create, message, note);
        form.setPadding(new Insets(28));
        form.setMaxWidth(560);
        form.setStyle(cardStyle());
        return form;
    }

    private VBox buildSignInForm() {
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        Label message = statusLabel();
        GridPane fields = fields(new String[]{"Username", "Password"},
                new javafx.scene.Node[]{username, password});
        Button signIn = primaryButton("Sign in");
        signIn.setOnAction(event -> {
            char[] secret = password.getText().toCharArray();
            try {
                onLogin.accept(accounts.login(username.getText(), secret));
                password.clear();
            } catch (RuntimeException ex) {
                Arrays.fill(secret, '\0');
                message.setText(ex.getMessage());
            }
        });
        VBox form = new VBox(16, fields, signIn, message);
        form.setPadding(new Insets(28));
        form.setStyle(cardStyle());
        return form;
    }

    private VBox buildRegistrationForm() {
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        PasswordField confirmPassword = new PasswordField();
        PasswordField referral = new PasswordField();
        ComboBox<UserRole> role = new ComboBox<>();
        role.getItems().setAll(UserRole.values());
        role.setValue(UserRole.RECEPTIONIST);
        role.setMaxWidth(Double.MAX_VALUE);
        role.setCellFactory(list -> roleCell());
        role.setButtonCell(roleCell());
        Label message = statusLabel();
        GridPane fields = fields(
                new String[]{"Username", "Password (at least 8 characters)", "Confirm password",
                        "Referral key", "Account role"},
                new javafx.scene.Node[]{username, password, confirmPassword, referral, role});
        Button create = primaryButton("Create account");
        create.setOnAction(event -> {
            if (!password.getText().equals(confirmPassword.getText())) {
                message.setText("The two passwords do not match.");
                return;
            }
            char[] secret = password.getText().toCharArray();
            try {
                Session created = accounts.register(username.getText(), secret, referral.getText(), role.getValue());
                onLogin.accept(created);
                password.clear();
                confirmPassword.clear();
                referral.clear();
            } catch (RuntimeException ex) {
                Arrays.fill(secret, '\0');
                message.setText(ex.getMessage());
            }
        });
        Label note = new Label("The referral key is reusable. Every new account must supply it and may choose "
                + "Administrator. Only share the key with people trusted to manage the hotel.");
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: #526579;");
        VBox form = new VBox(14, fields, create, message, note);
        form.setPadding(new Insets(24));
        form.setStyle(cardStyle());
        return form;
    }

    private static GridPane fields(String[] labels, javafx.scene.Node[] controls) {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        for (int i = 0; i < labels.length; i++) {
            Label label = new Label(labels[i]);
            label.setMinWidth(190);
            controls[i].setStyle("-fx-pref-width: 290px;");
            grid.addRow(i, label, controls[i]);
        }
        return grid;
    }

    private static Label statusLabel() {
        Label label = new Label();
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #a33b32;");
        return label;
    }

    private static Button primaryButton(String text) {
        Button button = new Button(text);
        button.setDefaultButton(true);
        button.setStyle("-fx-background-color: #17324d; -fx-text-fill: white; -fx-font-weight: bold;");
        return button;
    }

    private static String cardStyle() {
        return "-fx-background-color: white; -fx-background-radius: 10px; "
                + "-fx-border-color: #d7e0e8; -fx-border-radius: 10px;";
    }

    private static javafx.scene.control.ListCell<UserRole> roleCell() {
        return new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(UserRole item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item == UserRole.ADMINISTRATOR ? "Administrator" : "Receptionist");
            }
        };
    }
}
