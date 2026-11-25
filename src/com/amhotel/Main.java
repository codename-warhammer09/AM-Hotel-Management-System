package com.amhotel;

import javafx.application.Application;

/**
 * Plain Java entry point for IDE classpath launchers.
 * Keeping JavaFX's Application subclass separate avoids the JDK module-path pre-check.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        Application.launch(HotelApplication.class, args);
    }
}
