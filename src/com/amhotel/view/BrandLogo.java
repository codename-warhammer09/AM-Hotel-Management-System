package com.amhotel.view;

import com.amhotel.util.BrandingAssets;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

final class BrandLogo {
    private BrandLogo() {
    }

    static Node create(double width) {
        var resource = BrandingAssets.logoResource();
        if (resource != null) {
            Image image = new Image(resource.toExternalForm());
            if (!image.isError() && image.getWidth() >= 445 && image.getHeight() >= 365) {
                ImageView imageView = new ImageView(image);
                imageView.setViewport(new Rectangle2D(75, 175, 370, 190));
                imageView.setFitWidth(width);
                imageView.setPreserveRatio(true);
                imageView.setSmooth(true);
                imageView.setAccessibleText("AM Hotel Groups logo");
                StackPane frame = new StackPane(imageView);
                frame.setPadding(new Insets(8));
                frame.setStyle("-fx-background-color: white; -fx-background-radius: 8px;");
                frame.setAccessibleText("AM Hotel Groups logo");
                return frame;
            }
        }

        Label fallback = new Label(BrandingAssets.asciiHeader());
        fallback.setStyle("-fx-font-family: monospace; -fx-font-weight: bold; "
                + "-fx-font-size: 15px; -fx-text-fill: #111111; -fx-background-color: white; "
                + "-fx-padding: 12px; -fx-background-radius: 8px;");
        fallback.setAccessibleText("AM Hotel Groups");
        return fallback;
    }
}
