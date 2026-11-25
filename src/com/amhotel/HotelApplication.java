package com.amhotel;

import com.amhotel.controller.ApplicationController;
import javafx.application.Application;
import javafx.stage.Stage;

/** Owns the JavaFX window lifecycle and releases the active session key on exit. */
public final class HotelApplication extends Application {
    private ApplicationController controller;

    @Override
    public void start(Stage stage) {
        controller = new ApplicationController(stage);
        controller.showAuthentication();
    }

    @Override
    public void stop() {
        if (controller != null) {
            controller.close();
        }
    }
}
