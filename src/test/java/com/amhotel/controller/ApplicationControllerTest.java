package com.amhotel.controller;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationControllerTest {
    @Test
    void consoleShortcutRecognizesTypedAndPhysicalTildeKeys() {
        KeyEvent typedTilde = new KeyEvent(KeyEvent.KEY_TYPED, "~", "~", KeyCode.UNDEFINED,
                false, false, false, false);
        KeyEvent shiftedGrave = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.BACK_QUOTE,
                true, false, false, false);
        KeyEvent deadTilde = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.DEAD_TILDE,
                false, false, false, false);
        KeyEvent plainGrave = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.BACK_QUOTE,
                false, false, false, false);

        assertTrue(ApplicationController.isDeveloperConsoleShortcut(typedTilde));
        assertTrue(ApplicationController.isDeveloperConsoleShortcut(shiftedGrave));
        assertTrue(ApplicationController.isDeveloperConsoleShortcut(deadTilde));
        assertFalse(ApplicationController.isDeveloperConsoleShortcut(plainGrave));
    }
}
