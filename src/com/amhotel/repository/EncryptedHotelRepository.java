package com.amhotel.repository;

import com.amhotel.exception.PersistenceException;
import com.amhotel.model.HotelState;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stores the hotel snapshot as a versioned AES-GCM envelope around Java's local object format.
 */
public final class EncryptedHotelRepository implements Persistable<HotelState> {
    private static final int FILE_MAGIC = 0x414D4854;
    private static final int FILE_VERSION = 1;
    private static final int MAX_FILE_SIZE = 20_000_000;

    private final Path stateFile;

    public EncryptedHotelRepository(Path stateFile) {
        this.stateFile = stateFile;
    }

    public boolean exists() {
        return Files.exists(stateFile);
    }

    @Override
    public void save(HotelState state, byte[] dataKey) {
        byte[] serialized = serialize(state);
        CryptoSupport.EncryptedValue encrypted;
        try {
            encrypted = CryptoSupport.encrypt(dataKey, serialized);
        } finally {
            java.util.Arrays.fill(serialized, (byte) 0);
        }
        Path temporaryFile = stateFile.resolveSibling(stateFile.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            Files.createDirectories(stateFile.getParent());
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(temporaryFile))) {
                output.writeInt(FILE_MAGIC);
                output.writeInt(FILE_VERSION);
                output.writeInt(encrypted.iv().length);
                output.write(encrypted.iv());
                output.writeInt(encrypted.cipherText().length);
                output.write(encrypted.cipherText());
            }
            replaceFile(temporaryFile, stateFile);
        } catch (IOException ex) {
            throw new PersistenceException("Could not save the encrypted hotel records.", ex);
        } finally {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ex) {
                throw new PersistenceException("Could not clean up the temporary data file.", ex);
            }
        }
    }

    @Override
    public HotelState load(byte[] dataKey) {
        try {
            long fileSize = Files.size(stateFile);
            if (fileSize < 28 || fileSize > MAX_FILE_SIZE) {
                throw new PersistenceException("The saved hotel data has an invalid size.");
            }
            try (DataInputStream input = new DataInputStream(Files.newInputStream(stateFile))) {
                if (input.readInt() != FILE_MAGIC || input.readInt() != FILE_VERSION) {
                    throw new PersistenceException("The saved hotel data uses an unsupported format.");
                }
                int ivLength = input.readInt();
                if (ivLength != 12) {
                    throw new PersistenceException("The saved hotel data has an invalid encryption header.");
                }
                byte[] iv = input.readNBytes(ivLength);
                int encryptedLength = input.readInt();
                if (encryptedLength < 16 || encryptedLength > MAX_FILE_SIZE
                        || encryptedLength != input.available()) {
                    throw new PersistenceException("The saved hotel data is incomplete or malformed.");
                }
                byte[] cipherText = input.readNBytes(encryptedLength);
                byte[] plainText = CryptoSupport.decrypt(dataKey, iv, cipherText);
                Object decoded;
                try {
                    decoded = deserialize(plainText);
                } finally {
                    java.util.Arrays.fill(plainText, (byte) 0);
                }
                if (!(decoded instanceof HotelState state)) {
                    throw new PersistenceException("The saved file does not contain hotel records.");
                }
                validateState(state);
                return state;
            }
        } catch (IOException ex) {
            throw new PersistenceException("Could not read the encrypted hotel records.", ex);
        }
    }

    private static byte[] serialize(HotelState state) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(state);
            output.flush();
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new PersistenceException("Could not prepare hotel records for saving.", ex);
        }
    }

    private static Object deserialize(byte[] bytes) {
        try (ByteArrayInputStream source = new ByteArrayInputStream(bytes);
             ObjectInputStream input = new ObjectInputStream(source)) {
            input.setObjectInputFilter(EncryptedHotelRepository::filterSavedClass);
            return input.readObject();
        } catch (IOException | ClassNotFoundException ex) {
            throw new PersistenceException("The encrypted hotel records could not be decoded.", ex);
        }
    }

    private static ObjectInputFilter.Status filterSavedClass(ObjectInputFilter.FilterInfo info) {
        if (info.depth() > 50 || info.references() > 100_000 || info.streamBytes() > MAX_FILE_SIZE) {
            return ObjectInputFilter.Status.REJECTED;
        }
        Class<?> type = info.serialClass();
        if (type == null) {
            return ObjectInputFilter.Status.UNDECIDED;
        }
        if (type.isPrimitive()) {
            return ObjectInputFilter.Status.ALLOWED;
        }
        if (type.isArray()) {
            Class<?> component = type.getComponentType();
            return component.isPrimitive() || component == Object.class
                    || component.getName().startsWith("com.amhotel.model.")
                    ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
        }
        String name = type.getName();
        boolean allowed = name.startsWith("com.amhotel.model.")
                || name.equals("java.lang.String")
                || name.equals("java.lang.Enum")
                || name.equals("java.util.ArrayList")
                || name.equals("java.util.EnumMap")
                || name.equals("java.util.UUID")
                || name.equals("java.time.Ser")
                || name.equals("java.time.LocalDate")
                || name.equals("java.lang.Class");
        return allowed ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
    }

    private static void validateState(HotelState state) {
        if (state.getRooms().size() != HotelState.ROOM_COUNT) {
            throw new PersistenceException("Saved hotel data does not contain the expected room inventory.");
        }
        for (int i = 0; i < state.getRooms().size(); i++) {
            if (state.getRooms().get(i).getRoomNumber() != i + 1) {
                throw new PersistenceException("Saved room numbering is inconsistent.");
            }
        }
    }

    private static void replaceFile(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
