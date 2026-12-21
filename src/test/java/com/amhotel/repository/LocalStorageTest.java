package com.amhotel.repository;

import com.amhotel.exception.AccountException;
import com.amhotel.model.Guest;
import com.amhotel.model.GuestCategory;
import com.amhotel.model.HotelState;
import com.amhotel.model.IdentificationType;
import com.amhotel.model.InvoiceLine;
import com.amhotel.model.Person;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.UserRole;
import com.amhotel.service.AccountService;
import com.amhotel.service.HotelService;
import com.amhotel.service.RegistrationResult;
import com.amhotel.service.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalStorageTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void accountsAndEncryptedHotelRecordsSurviveASecondLogin() throws Exception {
        Path accountFile = temporaryDirectory.resolve("accounts.properties");
        AccountService accounts = new AccountService(new AccountRepository(accountFile));
        EncryptedHotelRepository hotelRepository =
                new EncryptedHotelRepository(temporaryDirectory.resolve("hotel-state.bin"));
        Path stateFile = temporaryDirectory.resolve("hotel-state.bin");
        char[] administratorPassword = "Admin-Password-742!".toCharArray();
        RegistrationResult firstAdmin = accounts.createFirstAdministrator("hoteladmin", administratorPassword);
        assertEquals(firstAdmin.referralKey(), accounts.getCurrentReferralKey(firstAdmin.session()));
        assertFalse(Files.readString(accountFile).contains(firstAdmin.referralKey()));
        HotelState state = new HotelState();
        HotelService hotelService = new HotelService(state);
        hotelService.checkIn("Suite",
                new Guest("Nadia Mir", "03004567891", "3520212345679"),
                LocalDate.of(2026, 11, 25));
        var completedStay = hotelService.checkIn("Standard",
                new Guest("Farah Ali", "03001112222", "3520212345680"),
                LocalDate.of(2026, 11, 25));
        var preview = hotelService.prepareInvoice(completedStay.getRoomNumber(),
                LocalDate.of(2026, 11, 26), java.util.List.of(new InvoiceLine("Room service", 1, 230)), 12.5);
        hotelService.finalizeCheckout(completedStay.getRoomNumber(), LocalDate.of(2026, 11, 26),
                preview, UserRole.ADMINISTRATOR, null);
        byte[] key = firstAdmin.session().copyDataKey();
        hotelRepository.save(state, key);
        Arrays.fill(key, (byte) 0);

        char[] newPassword = "FrontDesk-Password-992!".toCharArray();
        Session receptionist = accounts.register("frontdesk", newPassword,
                firstAdmin.referralKey(), UserRole.RECEPTIONIST);
        assertEquals(firstAdmin.referralKey(), accounts.getCurrentReferralKey(firstAdmin.session()));
        receptionist.close();
        assertEquals(2, accounts.getAccountSummaries().get(1).serialNumber());
        assertEquals("frontdesk", accounts.getAccountSummaries().get(1).username());

        Session signedIn = accounts.login("frontdesk", "FrontDesk-Password-992!".toCharArray());
        assertFalse(accounts.verifyAdministratorCredentials("frontdesk",
                "FrontDesk-Password-992!".toCharArray()));
        assertFalse(accounts.verifyAdministratorCredentials("hoteladmin",
                "Wrong-Password-742!".toCharArray()));
        assertTrue(accounts.verifyAdministratorCredentials("hoteladmin",
                "Admin-Password-742!".toCharArray()));
        byte[] loginKey = signedIn.copyDataKey();
        HotelState restored = hotelRepository.load(loginKey);

        assertEquals(RoomStatus.OCCUPIED, restored.getRoom(81).getStatus());
        assertEquals("Nadia Mir", restored.getRoom(81).getCurrentStay().getGuest().getFullName());
        assertEquals(GuestCategory.DOMESTIC,
                restored.getRoom(81).getCurrentStay().getGuest().getCategory());
        assertEquals(IdentificationType.CNIC,
                restored.getRoom(81).getCurrentStay().getGuest().getIdentificationType());
        assertEquals(2, restored.getStayHistory().size());
        var restoredInvoice = restored.getStayHistory().stream()
                .filter(stay -> stay.getGuest().getFullName().equals("Farah Ali"))
                .findFirst().orElseThrow().getInvoice();
        assertEquals(2_230, restoredInvoice.getSubtotal());
        assertEquals(278.75, restoredInvoice.getDiscountAmount());
        assertEquals(1_951.25, restoredInvoice.getTotal());
        assertFalse(Files.readString(accountFile).contains("FrontDesk-Password-992!"));
        assertFalse(new String(Files.readAllBytes(stateFile), java.nio.charset.StandardCharsets.ISO_8859_1)
                .contains("Nadia Mir"));
        assertThrows(AccountException.class, () -> accounts.register("intruder",
                "Some-Other-Password-123!".toCharArray(), "not-the-key", UserRole.ADMINISTRATOR));

        String replacementKey = accounts.rotateReferralKey(firstAdmin.session());
        assertEquals(replacementKey, accounts.getCurrentReferralKey(firstAdmin.session()));
        assertFalse(Files.readString(accountFile).contains(replacementKey));
        assertThrows(AccountException.class, () -> accounts.register("oldkeyuser",
                "Some-Other-Password-123!".toCharArray(), firstAdmin.referralKey(), UserRole.RECEPTIONIST));
        Session laterAdministrator = accounts.register("secondadmin",
                "Another-Password-778!".toCharArray(), replacementKey, UserRole.ADMINISTRATOR);
        assertEquals(UserRole.ADMINISTRATOR, laterAdministrator.getRole());

        byte[] encryptedFile = Files.readAllBytes(stateFile);
        encryptedFile[encryptedFile.length - 1] ^= 1;
        Files.write(stateFile, encryptedFile);
        assertThrows(com.amhotel.exception.PersistenceException.class,
                () -> hotelRepository.load(loginKey));

        Arrays.fill(loginKey, (byte) 0);
        firstAdmin.session().close();
        signedIn.close();
        laterAdministrator.close();
    }

    @Test
    void guestMetadataRoundTripsAndMissingLegacyMetadataDefaultsToUnknown() throws Exception {
        EncryptedHotelRepository repository =
                new EncryptedHotelRepository(temporaryDirectory.resolve("guest-metadata.bin"));
        byte[] key = new byte[32];
        HotelState state = new HotelState();
        Guest international = new Guest("Alex Smith", "+44 20-7946-0958", "AB 123-456",
                GuestCategory.INTERNATIONAL, IdentificationType.PASSPORT);
        state.addStay(new com.amhotel.model.Stay(1, international, LocalDate.of(2026, 12, 1)));

        Guest legacy = new Guest("Sam Lee", "03001234567", "3520212345671");
        convertToLegacyGuestRecord(legacy);
        state.addStay(new com.amhotel.model.Stay(2, legacy, LocalDate.of(2026, 12, 1)));

        repository.save(state, key);
        HotelState restored = repository.load(key);

        Guest restoredInternational = restored.getStayHistory().get(0).getGuest();
        assertEquals("+442079460958", restoredInternational.getContactNumber());
        assertEquals(GuestCategory.INTERNATIONAL, restoredInternational.getCategory());
        assertEquals(IdentificationType.PASSPORT, restoredInternational.getIdentificationType());
        Guest restoredLegacy = restored.getStayHistory().get(1).getGuest();
        assertEquals("legacy-id-42", restoredLegacy.getIdentificationNumber());
        assertEquals("+92 300 1234567", restoredLegacy.getContactNumber());
        assertEquals(GuestCategory.UNKNOWN, restoredLegacy.getCategory());
        assertEquals(IdentificationType.UNKNOWN, restoredLegacy.getIdentificationType());
    }

    @Test
    void failedInitialHotelSetupCanRemoveOnlyItsOwnAdministratorRegistry() {
        Path accountFile = temporaryDirectory.resolve("accounts.properties");
        AccountService accounts = new AccountService(new AccountRepository(accountFile));
        RegistrationResult firstAdmin = accounts.createFirstAdministrator(
                "hoteladmin", "Admin-Password-742!".toCharArray());

        accounts.rollbackFirstAdministrator(firstAdmin.session());

        assertFalse(accounts.isConfigured());
        firstAdmin.session().close();
        RegistrationResult retry = accounts.createFirstAdministrator(
                "hoteladmin", "Admin-Password-742!".toCharArray());
        assertTrue(accounts.isConfigured());
        retry.session().close();
    }

    @Test
    void invalidAccountCountIsReportedAsPersistenceFailure() throws Exception {
        Path accountFile = temporaryDirectory.resolve("accounts.properties");
        Files.writeString(accountFile, "account.count=0\n");
        AccountRepository repository = new AccountRepository(accountFile);

        assertThrows(com.amhotel.exception.PersistenceException.class, repository::load);
    }

    private static void convertToLegacyGuestRecord(Guest guest) throws ReflectiveOperationException {
        Field category = Guest.class.getDeclaredField("category");
        Field identificationType = Guest.class.getDeclaredField("identificationType");
        Field contactNumber = Guest.class.getDeclaredField("contactNumber");
        Field identificationNumber = Person.class.getDeclaredField("identificationNumber");
        category.setAccessible(true);
        identificationType.setAccessible(true);
        contactNumber.setAccessible(true);
        identificationNumber.setAccessible(true);
        category.set(guest, null);
        identificationType.set(guest, null);
        contactNumber.set(guest, "+92 300 1234567");
        identificationNumber.set(guest, "legacy-id-42");
    }
}
