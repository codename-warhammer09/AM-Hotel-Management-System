package com.amhotel.service;

import com.amhotel.model.Guest;
import com.amhotel.model.HotelState;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.Stay;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HotelServiceTest {
    @Test
    void sameDayCheckoutChargesOneNightAndKeepsTheCompletedStay() {
        HotelState hotel = new HotelState();
        HotelService service = new HotelService(hotel);
        LocalDate today = LocalDate.of(2026, 11, 25);

        Stay stay = service.checkIn("Standard",
                new Guest("Samira Khan", "03001234567", "PK-4451"), today);

        var invoice = service.checkOut(stay.getRoomNumber(), today, List.of(AddOnService.LAUNDRY));

        assertEquals(1, invoice.getNights());
        assertEquals(2_500, invoice.getTotal());
        assertEquals(RoomStatus.AVAILABLE, hotel.getRoom(stay.getRoomNumber()).getStatus());
        assertEquals(today, stay.getCheckOutDate());
        assertEquals(2_500, hotel.getTotalRevenue());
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
        assertThrows(IllegalArgumentException.class,
                () -> service.checkOut(stay.getRoomNumber(), today.minusDays(1), List.of()));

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
        hotelService.checkOut(stay.getRoomNumber(), arrival.plusDays(2), List.of());

        assertEquals(1, directory.searchByName("dia rah").size());
        assertEquals(1, directory.searchByIdentification("cnic-8899").size());
        assertEquals(arrival.plusDays(2), directory.searchByIdentification("CNIC-8899")
                .get(0).getCheckOutDate());
    }
}
