package com.amhotel.view;

import com.amhotel.model.UserRole;
import com.amhotel.service.AccountService;
import com.amhotel.service.RegistrationResult;
import com.amhotel.service.Session;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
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
    private final Runnable onQuit;

    public AuthenticationView(AccountService accounts, Consumer<Session> onLogin,
                              Consumer<RegistrationResult> onFirstSetup, Runnable onQuit) {
        this.accounts = accounts;
        this.onLogin = onLogin;
        this.onFirstSetup = onFirstSetup;
        this.onQuit = onQuit;
        setPadding(new Insets(24));

        // Load css file
        getStylesheets().add(getClass().getResource("/com/amhotel/view/css/authentication.css").toExternalForm());

        getStyleClass().add("authentication-background");

        Label title = new Label("AM HOTEL MANAGEMENT SYSTEM");
        title.getStyleClass().add("title-label");

        Label subtitle = new Label("Manage guest stays and hotel operations in one place.");
        subtitle.getStyleClass().add("subtitle-label");

        VBox heading = new VBox(8, BrandLogo.create(200), title, subtitle);
        heading.setAlignment(Pos.CENTER);
        heading.setPadding(new Insets(0, 0, 20, 0));
        setTop(heading);

        javafx.scene.Node content;
        if (accounts.isConfigured()) {
            content = buildAccountTabs();
        } else {
            content = buildFirstAdministratorForm();
        }

        StackPane contentFrame = new StackPane(content);
        contentFrame.setAlignment(Pos.TOP_CENTER);

        ScrollPane forms = new ScrollPane(contentFrame);
        forms.setFitToWidth(true);
        forms.setFitToHeight(false);
        forms.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        forms.getStyleClass().add("forms");
        setCenter(forms);

        Button quit = new Button("Quit application");
        quit.setAccessibleHelp("Close AM Hotel Management System.");
        quit.setOnAction(event -> this.onQuit.run());
        quit.getStyleClass().add("white-button");

        HBox footer = new HBox(quit);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.setPadding(new Insets(12, 0, 0, 0));
        setBottom(footer);
    }

    private TabPane buildAccountTabs() {
        TabPane tabs = new TabPane();
        tabs.getStyleClass().add("tabs");

        Tab signIn = new Tab("Sign In", buildSignInForm());
        signIn.setClosable(false);

        Tab createAccount = new Tab("Create Account", buildRegistrationForm());
        createAccount.setClosable(false);

        tabs.getTabs().setAll(signIn, createAccount);
        tabs.setMaxWidth(560);
        fitToSelectedTabContent(tabs);
        return tabs;
    }

    private static void fitToSelectedTabContent(TabPane tabs) {
        Runnable resize = () -> Platform.runLater(() -> {
            Tab selected = tabs.getSelectionModel().getSelectedItem();
            if (selected == null || tabs.getScene() == null || tabs.getWidth() <= 0) {
                return;
            }

            tabs.applyCss();
            tabs.layout();
            Node header = tabs.lookup(".tab-header-area");
            if (header == null) {
                return;
            }

            double width = tabs.getWidth();
            double headerHeight = header.getLayoutBounds().getHeight();
            tabs.setPrefHeight(selected.getContent().prefHeight(width) + headerHeight
                    + tabs.getInsets().getTop() + tabs.getInsets().getBottom());
        });
        tabs.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, selected) -> resize.run());
        tabs.widthProperty().addListener((observable, previous, width) -> resize.run());
        tabs.sceneProperty().addListener((observable, previous, scene) -> {
            if (scene != null) {
                resize.run();
            }
        });
    }

    private VBox buildFirstAdministratorForm() {
        TextField username = new TextField();
        username.setPromptText("Administrator username");

        PasswordField password = new PasswordField();
        password.setPromptText("At least 8 characters");
        PasswordField confirmPassword = new PasswordField();
        confirmPassword.setPromptText("Re-enter password");
        Label message = statusLabel();
        VBox fields = fields(
                new String[]{"Administrator username", "Password (at least 8 characters)", "Confirm password"},
                new Control[]{username, password, confirmPassword});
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
        note.setMaxWidth(Double.MAX_VALUE);
        VBox form = new VBox(16, fields, create, message, note);
        form.getStyleClass().add("auth-form");
        form.setPadding(new Insets(28));
        form.setMaxWidth(560);
        form.setPrefWidth(560);
        Platform.runLater(username::requestFocus);
        return form;
    }

    private VBox buildSignInForm() {
        TextField username = new TextField();
        username.setPromptText("Username");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        Label message = statusLabel();
        VBox fields = fields(new String[]{"Username", "Password"},
                new Control[]{username, password});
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
        form.getStyleClass().add("auth-form");
        form.setPadding(new Insets(28));
        form.setMaxWidth(Double.MAX_VALUE);
        Platform.runLater(username::requestFocus);
        return form;
    }

    private VBox buildRegistrationForm() {
        TextField username = new TextField();
        username.setPromptText("Username");
        PasswordField password = new PasswordField();
        password.setPromptText("At least 8 characters");
        PasswordField confirmPassword = new PasswordField();
        confirmPassword.setPromptText("Re-enter password");
        PasswordField referral = new PasswordField();
        referral.setPromptText("Referral key");
        ComboBox<UserRole> role = new ComboBox<>();
        role.getItems().setAll(UserRole.values());
        role.setValue(UserRole.RECEPTIONIST);
        role.setMaxWidth(Double.MAX_VALUE);
        role.setCellFactory(list -> roleCell());
        role.setButtonCell(roleCell());
        Label message = statusLabel();
        VBox fields = fields(
                new String[]{"Username", "Password (at least 8 characters)", "Confirm password",
                        "Referral key", "Account role"},
                new Control[]{username, password, confirmPassword, referral, role});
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
        note.setMaxWidth(Double.MAX_VALUE);
        VBox form = new VBox(14, fields, create, message, note);
        form.getStyleClass().add("auth-form");
        form.setPadding(new Insets(24));
        form.setMaxWidth(Double.MAX_VALUE);
        return form;
    }

    private static VBox fields(String[] labels, Control[] controls) {
        VBox fields = new VBox(12);
        for (int i = 0; i < labels.length; i++) {
            Label label = new Label(labels[i]);
            label.setWrapText(true);
            label.setLabelFor(controls[i]);
            controls[i].setAccessibleHelp(labels[i]);
            controls[i].setMaxWidth(Double.MAX_VALUE);
            controls[i].getStyleClass().add("auth-field");
            fields.getChildren().add(new VBox(5, label, controls[i]));
        }
        return fields;
    }

    private static Label statusLabel() {
        Label label = new Label();
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.getStyleClass().add("status-label");
        label.setStyle("-fx-text-fill: #a33b32;");
        return label;
    }

    private static Button primaryButton(String text) {
        Button button = new Button(text);
        button.setDefaultButton(true);
        button.getStyleClass().add("black-button");
        return button;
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
