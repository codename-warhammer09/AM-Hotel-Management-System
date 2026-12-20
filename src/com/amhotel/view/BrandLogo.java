package com.amhotel.view;

import com.amhotel.util.BrandingAssets;
// import javafx.scene.Parent;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

final class BrandLogo {
    private BrandLogo() {}

    static Node create(double width) {
        var resource = BrandingAssets.logoResource();
        if (resource != null) {
            Image image = new Image(resource.toExternalForm());
            if (!image.isError() && image.getWidth() > 0 && image.getHeight() > 0) {
                ImageView imageView = new ImageView(image);
                imageView.setFitWidth(width);
                imageView.setFitHeight(width);
                imageView.setPreserveRatio(true);
                imageView.setSmooth(true);
                imageView.setAccessibleText("AM Hotel Groups logo");
                StackPane frame = new StackPane(imageView);
                frame.setStyle("-fx-background-color: #fff6e3; -fx-background-radius: 10px;");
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
