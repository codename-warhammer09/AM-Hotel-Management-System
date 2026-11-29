package com.amhotel.view;

import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Displays a generated referral key with an explicit copy action. */
public final class ReferralKeyNotice {
    private ReferralKeyNotice() {
    }

    public static void show(String title, String header, String referralKey) {
        Alert notice = new Alert(Alert.AlertType.INFORMATION);
        notice.setTitle(title);
        notice.setHeaderText(header);
        TextField key = new TextField(referralKey);
        key.setEditable(false);
        key.setPrefColumnCount(32);
        Label copyStatus = new Label();
        Button copy = new Button("Copy referral key");
        copy.setOnAction(event -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(referralKey);
            copyStatus.setText(Clipboard.getSystemClipboard().setContent(content)
                    ? "Referral key copied." : "Could not copy the referral key.");
        });
        HBox keyRow = new HBox(10, key, copy);
        VBox body = new VBox(10, new Label("Keep this reusable key for future account creation."),
                keyRow, copyStatus);
        body.setPadding(new Insets(8, 0, 0, 0));
        notice.getDialogPane().setContent(body);
        notice.showAndWait();
    }
}
