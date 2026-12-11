package com.amhotel.view;
// Just the JavaFX implementation for the GUI side.
// Effectively 'rendering' our super-duper cool Dev Console.
import com.amhotel.service.DeveloperConsoleService;
import com.amhotel.service.DeveloperConsoleService.CommandResult;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** Semi-transparent in-window developer terminal. */
public final class DeveloperConsoleView extends StackPane {
    private final DeveloperConsoleService console;
    private final TextArea output = new TextArea();
    private final TextField commandInput = new TextField();
    private final PasswordField passwordInput = new PasswordField();
    private final Label prompt = new Label();
    private final Label status = new Label("LOCKED");
    private final List<String> commandHistory = new ArrayList<>();
    private int historyIndex;
    private boolean authenticated;
    private boolean pendingNewPasscode;
    private boolean ready;

    public DeveloperConsoleView(DeveloperConsoleService console) {
        this.console = console;
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: rgba(0, 0, 0, 0.68);");
        setVisible(false);
        setManaged(false);

        Label title = new Label("AMHM DEVELOPER CONSOLE");
        title.setStyle("-fx-font-family: monospace; -fx-font-size: 18px; -fx-font-weight: bold; "
                + "-fx-text-fill: #80ff9b;");
        Button close = new Button("Close  [Esc]");
        close.setCancelButton(true);
        close.setStyle("-fx-background-color: transparent; -fx-text-fill: #b4d6be; "
                + "-fx-border-color: #4c7258; -fx-border-radius: 5px; "
                + "-fx-background-radius: 5px; -fx-font-size: 11px;");
        close.setOnAction(event -> closeConsole());
        status.setStyle("-fx-font-family: monospace; -fx-font-size: 10px; -fx-font-weight: bold; "
                + "-fx-text-fill: #07120b; -fx-background-color: #80ff9b; "
                + "-fx-background-radius: 8px; -fx-padding: 3 8 3 8;");
        HBox titleRow = new HBox(10, title, status);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        StackPane heading = new StackPane(titleRow, close);
        StackPane.setAlignment(title, Pos.CENTER_LEFT);
        StackPane.setAlignment(close, Pos.TOP_RIGHT);
        heading.setMinHeight(28);

        output.setEditable(false);
        output.setWrapText(true);
        output.setPrefRowCount(16);
        output.setMinHeight(260);
        output.setStyle("-fx-control-inner-background: #07120b; -fx-text-fill: #8dffa4; "
                + "-fx-font-family: monospace; -fx-font-size: 13px; "
                + "-fx-highlight-fill: #285d36; -fx-highlight-text-fill: #07120b;");
        prompt.setWrapText(true);
        prompt.setStyle("-fx-font-family: monospace; -fx-text-fill: #8dffa4; -fx-font-size: 12px;");
        commandInput.setPromptText("Type a command...");
        passwordInput.setPromptText("Enter passcode");
        commandInput.setStyle("-fx-control-inner-background: #07120b; -fx-text-fill: #8dffa4; "
                + "-fx-font-family: monospace; -fx-background-radius: 5px;");
        passwordInput.setStyle("-fx-control-inner-background: #07120b; -fx-text-fill: #8dffa4; "
                + "-fx-font-family: monospace; -fx-background-radius: 5px;");
        commandInput.setOnAction(event -> submit());
        passwordInput.setOnAction(event -> submit());
        commandInput.setOnKeyPressed(event -> handleCommandHistory(event.getCode()));
        Button submit = new Button("Enter");
        submit.setDefaultButton(true);
        submit.setStyle("-fx-background-color: #54d879; -fx-text-fill: #07120b; "
                + "-fx-font-weight: bold; -fx-background-radius: 5px;");
        submit.setOnAction(event -> submit());
        HBox inputRow = new HBox(8, commandInput, passwordInput, submit);
        HBox.setHgrow(commandInput, Priority.ALWAYS);
        HBox.setHgrow(passwordInput, Priority.ALWAYS);

        VBox terminal = new VBox(12, heading, output, prompt, inputRow);
        VBox.setVgrow(output, Priority.ALWAYS);
        terminal.setMaxWidth(850);
        terminal.setMaxHeight(570);
        terminal.setPadding(new Insets(22));
        terminal.setStyle("-fx-background-color: rgba(5, 15, 9, 0.97); "
                + "-fx-border-color: #54d879; -fx-border-width: 2px; "
                + "-fx-border-radius: 10px; -fx-background-radius: 10px;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.7), 24, 0.3, 0, 6);");
        ScrollPane scroll = new ScrollPane(terminal);
        scroll.setFitToWidth(true);
        scroll.setMaxWidth(900);
        scroll.setMaxHeight(620);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        getChildren().add(scroll);
        StackPane.setMargin(scroll, new Insets(55, 20, 20, 20));
        showCommandInput(false);
    }

    public boolean isOpen() {
        return isVisible();
    }

    public void open() {
        setVisible(true);
        setManaged(true);
        authenticated = false;
        pendingNewPasscode = false;
        ready = false;
        commandHistory.clear();
        historyIndex = 0;
        commandInput.clear();
        passwordInput.clear();
        output.clear();
        updateStatus("LOCKED");
        append("AMHM Developer Console");
        try {
            console.open();
            ready = true;
            prompt.setText("Developer authentication required (case-sensitive):");
            showCommandInput(true);
            Platform.runLater(passwordInput::requestFocus);
        } catch (RuntimeException ex) {
            prompt.setText("Console initialization failed. Audit logging is unavailable.");
            append("ERROR: " + messageOf(ex));
            updateStatus("UNAVAILABLE");
            commandInput.setDisable(true);
            passwordInput.setDisable(true);
        }
    }

    public void closeConsole() {
        if (pendingNewPasscode) {
            try {
                console.cancelNewPasscode();
                pendingNewPasscode = false;
            } catch (RuntimeException ex) {
                append("ERROR: " + messageOf(ex));
                return;
            }
        }
        setVisible(false);
        setManaged(false);
        commandInput.clear();
        passwordInput.clear();
        authenticated = false;
        pendingNewPasscode = false;
        historyIndex = commandHistory.size();
    }

    private void submit() {
        if (!ready) {
            return;
        }
        if (!authenticated) {
            char[] passcode = passwordInput.getText().toCharArray();
            passwordInput.clear();
            try {
                authenticated = console.authenticate(passcode);
                if (authenticated) {
                    append("Access granted.");
                    prompt.setText("Enter command:");
                    updateStatus("AUTHENTICATED");
                    showCommandInput(false);
                    Platform.runLater(commandInput::requestFocus);
                } else {
                    append("Access denied.");
                    prompt.setText("Developer authentication required (case-sensitive):");
                    updateStatus("LOCKED");
                    Platform.runLater(passwordInput::requestFocus);
                }
            } catch (RuntimeException ex) {
                append("ERROR: " + messageOf(ex));
            }
            return;
        }
        if (pendingNewPasscode) {
            char[] passcode = passwordInput.getText().toCharArray();
            passwordInput.clear();
            try {
                console.setNewPasscode(passcode);
                pendingNewPasscode = false;
                append("Developer passcode updated.");
                prompt.setText("Enter command:");
                updateStatus("AUTHENTICATED");
                showCommandInput(false);
                Platform.runLater(commandInput::requestFocus);
            } catch (RuntimeException ex) {
                append("ERROR: " + messageOf(ex));
                prompt.setText("Enter a new developer passcode (at least 8 characters):");
                updateStatus("PASSCODE");
                Platform.runLater(passwordInput::requestFocus);
            }
            return;
        }

        String entered = commandInput.getText();
        commandInput.clear();
        if (entered == null || entered.isBlank()) {
            return;
        }
        commandHistory.add(entered);
        historyIndex = commandHistory.size();
        append("> " + entered);
        try {
            CommandResult result = console.execute(entered);
            if (result.clearsOutput()) {
                output.clear();
            } else {
                append(result.output());
            }
            if (result.requestsNewPasscode()) {
                pendingNewPasscode = true;
                prompt.setText(result.output());
                updateStatus("PASSCODE");
                showCommandInput(true);
                Platform.runLater(passwordInput::requestFocus);
            }
        } catch (RuntimeException ex) {
            append("ERROR: " + messageOf(ex));
        }
    }

    private void showCommandInput(boolean passwordMode) {
        commandInput.setVisible(!passwordMode);
        commandInput.setManaged(!passwordMode);
        passwordInput.setVisible(passwordMode);
        passwordInput.setManaged(passwordMode);
        commandInput.setDisable(false);
        passwordInput.setDisable(false);
    }

    private void handleCommandHistory(KeyCode key) {
        if (commandHistory.isEmpty()) {
            return;
        }
        if (key == KeyCode.UP) {
            historyIndex = Math.max(0, historyIndex - 1);
            commandInput.setText(commandHistory.get(historyIndex));
            commandInput.positionCaret(commandInput.getText().length());
        } else if (key == KeyCode.DOWN) {
            if (historyIndex < commandHistory.size() - 1) {
                historyIndex++;
                commandInput.setText(commandHistory.get(historyIndex));
            } else {
                historyIndex = commandHistory.size();
                commandInput.clear();
            }
            commandInput.positionCaret(commandInput.getText().length());
        }
    }

    private void updateStatus(String text) {
        status.setText(text);
        status.setStyle("-fx-font-family: monospace; -fx-font-size: 10px; -fx-font-weight: bold; "
                + "-fx-text-fill: " + ("UNAVAILABLE".equals(text) ? "#fff2f0" : "#07120b") + "; "
                + "-fx-background-color: " + ("AUTHENTICATED".equals(text) ? "#80ff9b"
                        : "UNAVAILABLE".equals(text) ? "#b84a43" : "#f0c66a") + "; "
                + "-fx-background-radius: 8px; -fx-padding: 3 8 3 8;");
    }

    private void append(String line) {
        output.appendText(line + System.lineSeparator());
        output.positionCaret(output.getLength());
        Platform.runLater(() -> output.setScrollTop(Double.MAX_VALUE));
    }

    private static String messageOf(RuntimeException exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }
}
