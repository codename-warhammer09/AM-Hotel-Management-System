package com.amhotel.service;

import com.amhotel.model.Guest;
import com.amhotel.model.HotelState;
import com.amhotel.model.InvoiceLine;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.Stay;
import com.amhotel.model.UserRole;
import com.amhotel.repository.AccountRepository;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotelServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void sameDayCheckoutChargesOneNightAndKeepsTheCompletedStay() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);

        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "3520212345671"), today);

        var invoice = service.prepareInvoice(stay.getRoomNumber(), today,
                List.of(AddOnService.LAUNDRY.toInvoiceLine()), 0);
        assertEquals(RoomStatus.OCCUPIED, hotel.getRoom(stay.getRoomNumber()).getStatus());
        service.finalizeCheckout(stay.getRoomNumber(), today, invoice, UserRole.ADMINISTRATOR, null);

        assertEquals(1, invoice.getNights());
        assertEquals(2_500, invoice.getTotal());
        assertEquals(RoomStatus.AVAILABLE, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertEquals(today, stay.getCheckOutDate());
        assertEquals(2_500, hotel.getTotalRevenue());
    }

    @Test
    void invoicePreviewSupportsCustomExpensesAndDiscountsWithoutCheckingOut() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate arrival = LocalDate.of(2026, 11, 25);
        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "3520212345671"), arrival);

        assertThrows(IllegalArgumentException.class, () -> service.finalizeCheckout(stay.getRoomNumber(),
                arrival.plusDays(2), service.prepareInvoice(stay.getRoomNumber(), arrival.plusDays(2),
                        List.of(new InvoiceLine("Room service", 1, 200)), 26),
                UserRole.RECEPTIONIST, null));
        var preview = service.prepareInvoice(stay.getRoomNumber(), arrival.plusDays(2),
                List.of(new InvoiceLine("Room service", 1, 200)), 30);

        assertEquals(4_200, preview.getSubtotal());
        assertEquals(1_260, preview.getDiscountAmount());
        assertEquals(2_940, preview.getTotal());
        assertEquals(RoomStatus.OCCUPIED, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertNull(stay.getCheckOutDate());
        assertEquals(0, hotel.getTotalRevenue());
        assertThrows(IllegalArgumentException.class, () -> service.finalizeCheckout(
                stay.getRoomNumber(), arrival.plusDays(2), preview, UserRole.RECEPTIONIST, "hoteladmin"));
        AccountService accounts = new AccountService(
                new AccountRepository(temporaryDirectory.resolve("accounts.properties")));
        RegistrationResult administrator = accounts.createFirstAdministrator(
                "hoteladmin", "Admin-Password-742!".toCharArray());
        AccountService.AdministratorApproval approval = accounts.authenticateAdministrator(
                "hoteladmin", "Admin-Password-742!".toCharArray());
        assertNotNull(approval);
        service.finalizeCheckoutWithApproval(stay.getRoomNumber(), arrival.plusDays(2), preview,
                UserRole.RECEPTIONIST, approval);
        assertEquals(RoomStatus.AVAILABLE, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertEquals(2_940, hotel.getTotalRevenue());
        administrator.session().close();
    }

    @Test
    void fullAdministratorDiscountCannotCreateNegativeRevenue() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);
        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "3520212345671"), today);
        var invoice = service.prepareInvoice(stay.getRoomNumber(), today, List.of(), 100);

        assertEquals(0, invoice.getTotal());
        service.finalizeCheckout(stay.getRoomNumber(), today, invoice, UserRole.ADMINISTRATOR, null);
        assertEquals(0, hotel.getTotalRevenue());
    }

    @Test
    void failedCheckoutSaveCanRestoreTheActiveStayAndRevenue() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);
        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "3520212345671"), today);
        var invoice = service.prepareInvoice(stay.getRoomNumber(), today, List.of(), 0);
        service.finalizeCheckout(stay.getRoomNumber(), today, invoice, UserRole.ADMINISTRATOR, null);

        service.rollbackCheckout(stay.getRoomNumber(), stay, invoice);

        assertTrue(stay.isActive());
        assertEquals(RoomStatus.OCCUPIED, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertEquals(0, hotel.getTotalRevenue());
    }

    @Test
    void occupiedAndMaintenanceRoomsCannotBeDoubleBookedOrCheckedOutInThePast() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);
        Stay stay = service.checkIn("Deluxe",
                new Guest("Areeba Ahmed", "03001112222", "3520212345671"), today);

        assertThrows(IllegalStateException.class, () -> service.checkIn("Deluxe",
                new Guest("Areeba Ahmed (second booking)", "03002223333", "3520212345671"), today));
        assertThrows(IllegalArgumentException.class, () -> service.prepareInvoice(stay.getRoomNumber(),
                today.minusDays(1), List.of(), 0));

        assertThrows(IllegalStateException.class, () -> service.setRoomInMaintenance(stay.getRoomNumber(), true));
        service.setRoomInMaintenance(52, true);
        Stay nextGuest = service.checkIn("Deluxe",
                new Guest("Third Guest", "03003334444", "3520212345672"), today);
        assertEquals(53, nextGuest.getRoomNumber());
        assertEquals(RoomStatus.MAINTENANCE, hotel.getRoom(52).getStatus());
    }

    @Test
    void guestDirectoryFindsPastVisitsByPartialNameAndExactIdentification() {
        HotelState hotel = new HotelState();
        HotelService hotelService = new HotelService(hotel);
        GuestDirectoryService directory = new GuestDirectoryService(hotel);
        LocalDate arrival = LocalDate.of(2026, 11, 20);
        Stay stay = hotelService.checkIn("Standard",
                new Guest("Nadia Rahman", "03005556666", "3520212345673"), arrival);
        var invoice = hotelService.prepareInvoice(stay.getRoomNumber(), arrival.plusDays(2),
                List.of(), 0);
        hotelService.finalizeCheckout(stay.getRoomNumber(), arrival.plusDays(2), invoice,
                UserRole.ADMINISTRATOR, null);

        assertEquals(1, directory.searchByName("dia rah").size());
        assertEquals(1, directory.searchByIdentification("35202-1234567-3").size());
        assertEquals(arrival.plusDays(2), directory.searchByIdentification("3520212345673")
                .get(0).getCheckOutDate());
    }

    @Test
    void failedPersistenceRollsBackCheckInAndRevenueState() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        Stay stay = service.checkIn("Standard",
                new Guest("Mina Ali", "03001112222", "3520212345674"), LocalDate.of(2026, 11, 25));

        assertThrows(IllegalStateException.class, () -> service.persistOrRollback(
                () -> { throw new IllegalStateException("disk unavailable"); },
                () -> service.rollbackCheckIn(stay)));

        assertEquals(RoomStatus.AVAILABLE, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertNull(hotel.getRoom(stay.getRoomNumber()).getCurrentStay());
        assertTrue(hotel.getStayHistory().isEmpty());
        assertEquals(0, hotel.getTotalRevenue());
    }

    @Test
    void financialSummaryUsesRevenueFromRequestedCheckoutMonth() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate september = LocalDate.of(2026, 9, 30);
        Stay septemberStay = service.checkIn("Standard",
                new Guest("September Guest", "03000000001", "3520212345675"), september);
        var septemberInvoice = service.prepareInvoice(septemberStay.getRoomNumber(),
                LocalDate.of(2026, 10, 1), List.of(), 0);
        service.finalizeCheckout(septemberStay.getRoomNumber(), LocalDate.of(2026, 10, 1),
                septemberInvoice, UserRole.ADMINISTRATOR, null);

        Stay octoberStay = service.checkIn("Standard",
                new Guest("October Guest", "03000000002", "3520212345676"), LocalDate.of(2026, 10, 1));
        var octoberInvoice = service.prepareInvoice(octoberStay.getRoomNumber(),
                LocalDate.of(2026, 10, 3), List.of(), 0);
        service.finalizeCheckout(octoberStay.getRoomNumber(), LocalDate.of(2026, 10, 3),
                octoberInvoice, UserRole.ADMINISTRATOR, null);

        assertEquals(6_000, hotel.getTotalRevenue());
        assertEquals(6_000, service.getFinancialSummary(YearMonth.of(2026, 10)).getGrossRevenue());
        assertEquals(0, service.getFinancialSummary(YearMonth.of(2026, 9)).getGrossRevenue());
    }
}
