package com.amhotel.service;

import com.amhotel.model.UserRole;

import java.util.Arrays;

/**
 * A successful local login and the temporary key used to open this hotel's records.
 */
public final class Session implements AutoCloseable {
    private final String username;
    private final UserRole role;
    private final byte[] dataKey;

    Session(String username, UserRole role, byte[] dataKey) {
        this.username = username;
        this.role = role;
        this.dataKey = dataKey.clone();
    }

    public String getUsername() {
        return username;
    }

    public UserRole getRole() {
        return role;
    }

    public byte[] copyDataKey() {
        return dataKey.clone();
    }

    @Override
    public void close() {
        Arrays.fill(dataKey, (byte) 0);
    }
}
