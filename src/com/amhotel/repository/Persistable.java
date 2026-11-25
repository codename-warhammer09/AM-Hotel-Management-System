package com.amhotel.repository;

/**
 * Persistence contract for a record protected by a caller-owned encryption key.
 */
public interface Persistable<T> {
    void save(T value, byte[] encryptionKey);

    T load(byte[] encryptionKey);
}
