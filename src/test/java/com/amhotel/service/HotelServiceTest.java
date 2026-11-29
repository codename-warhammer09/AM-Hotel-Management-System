package com.amhotel.service;

import com.amhotel.model.Guest;
import com.amhotel.model.HotelState;
import com.amhotel.model.InvoiceLine;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.Stay;
import com.amhotel.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotelServiceTest {
    @Test
    void sameDayCheckoutChargesOneNightAndKeepsTheCompletedStay() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);

        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "PK-4451"), today);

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
                new Guest("Samira Khan", "03001234567", "PK-4451"), arrival);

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
        service.finalizeCheckout(stay.getRoomNumber(), arrival.plusDays(2), preview,
                UserRole.RECEPTIONIST, "hoteladmin");
        assertEquals(RoomStatus.AVAILABLE, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertEquals(2_940, hotel.getTotalRevenue());
    }

    @Test
    void fullAdministratorDiscountCannotCreateNegativeRevenue() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);
        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "PK-4451"), today);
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
                new Guest("Samira Khan", "03001234567", "PK-4451"), today);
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
                new Guest("Areeba Ahmed", "03001112222", "PK-9001"), today);

        assertThrows(IllegalStateException.class, () -> service.checkIn("Deluxe",
                new Guest("Areeba Ahmed (second booking)", "03002223333", "PK-9001"), today));
        assertThrows(IllegalArgumentException.class, () -> service.prepareInvoice(stay.getRoomNumber(),
                today.minusDays(1), List.of(), 0));

        assertThrows(IllegalStateException.class, () -> service.setRoomInMaintenance(stay.getRoomNumber(), true));
        service.setRoomInMaintenance(52, true);
        Stay nextGuest = service.checkIn("Deluxe",
                new Guest("Third Guest", "03003334444", "PK-9003"), today);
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
                new Guest("Nadia Rahman", "03005556666", "CNIC-8899"), arrival);
        var invoice = hotelService.prepareInvoice(stay.getRoomNumber(), arrival.plusDays(2),
                List.of(), 0);
        hotelService.finalizeCheckout(stay.getRoomNumber(), arrival.plusDays(2), invoice,
                UserRole.ADMINISTRATOR, null);

        assertEquals(1, directory.searchByName("dia rah").size());
        assertEquals(1, directory.searchByIdentification("cnic-8899").size());
        assertEquals(arrival.plusDays(2), directory.searchByIdentification("CNIC-8899")
                .get(0).getCheckOutDate());
    }
}
