package com.amhotel.service;

import com.amhotel.repository.ThemePreferenceRepository;

public final class ThemePreferenceService {
    private final ThemePreferenceRepository repository;

    public ThemePreferenceService(ThemePreferenceRepository repository) {
        this.repository = repository;
    }

    public Theme getTheme(String username) {
        return repository.load(username);
    }

    public void setTheme(String username, Theme theme) {
        repository.save(username, theme);
    }

    public enum Theme {
        LIGHT,
        DARK
    }
}
