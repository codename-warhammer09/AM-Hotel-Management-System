package com.amhotel.repository;

import com.amhotel.service.ThemePreferenceService.Theme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThemePreferenceRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void savesThemePerUsernameAndDefaultsOtherUsersToLight() {
        ThemePreferenceRepository repository =
                new ThemePreferenceRepository(temporaryDirectory.resolve("user-preferences.properties"));
        repository.save("frontdesk", Theme.DARK);

        assertEquals(Theme.DARK, repository.load("frontdesk"));
        assertEquals(Theme.LIGHT, repository.load("hoteladmin"));
    }
}
