package com.amhotel.service;

import com.amhotel.model.Department;
import com.amhotel.model.DeluxeRoom;
import com.amhotel.model.FinancialSummary;
import com.amhotel.model.Guest;
import com.amhotel.model.HotelState;
import com.amhotel.model.Invoice;
import com.amhotel.model.InvoiceLine;
import com.amhotel.model.Room;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.StandardRoom;
import com.amhotel.model.StaffDepartment;
import com.amhotel.model.Stay;
import com.amhotel.model.SuiteRoom;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps booking and finance rules out of the JavaFX event handlers.
 */
public final class HotelService {
    private final HotelState hotel;

    public HotelService(HotelState hotel) {
        this.hotel = hotel;
    }

    public Stay checkIn(String preferredType, Guest guest, LocalDate checkInDate) {
        if (preferredType == null || guest == null || checkInDate == null) {
            throw new IllegalArgumentException("Room type, guest details, and check-in date are required.");
        }
        boolean alreadyStaying = hotel.getStayHistory().stream()
                .anyMatch(stay -> stay.isActive() && stay.getGuest().getIdentificationNumber()
                        .equalsIgnoreCase(guest.getIdentificationNumber()));
        if (alreadyStaying) {
            throw new IllegalStateException("This guest already has an active room.");
        }

        Room room = hotel.getRooms().stream()
                .filter(candidate -> matchesType(candidate, preferredType))
                .filter(candidate -> candidate.getStatus() == RoomStatus.AVAILABLE)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No available rooms of that type remain."));

        Stay stay = new Stay(room.getRoomNumber(), guest, checkInDate);
        room.checkIn(stay);
        hotel.addStay(stay);
        return stay;
    }

    public Invoice checkOut(int roomNumber, LocalDate checkOutDate, List<AddOnService> selectedAddOns) {
        Room room = hotel.getRoom(roomNumber);
        Stay stay = room.getCurrentStay();
        if (stay == null) {
            throw new IllegalStateException("That room has no active guest.");
        }
        if (checkOutDate == null || checkOutDate.isBefore(stay.getCheckInDate())) {
            throw new IllegalArgumentException("Check-out date cannot be earlier than check-in.");
        }

        // A same-day departure is billed as one night for consistent front-desk billing.
        long elapsedNights = ChronoUnit.DAYS.between(stay.getCheckInDate(), checkOutDate);
        int nights = (int) Math.max(1, elapsedNights);
        double roomCharges = nights * room.getNightlyRate();
        List<InvoiceLine> lines = selectedAddOns == null ? List.of()
                : selectedAddOns.stream().distinct().map(AddOnService::toInvoiceLine).toList();
        Invoice invoice = new Invoice(nights, roomCharges, lines);

        stay.complete(checkOutDate, invoice);
        room.checkOut();
        hotel.addRevenue(invoice.getTotal());
        return invoice;
    }

    public Invoice estimateInvoice(int roomNumber, int nights, List<AddOnService> selectedAddOns) {
        if (nights < 1) {
            throw new IllegalArgumentException("Estimated stay must be at least one night.");
        }
        Room room = hotel.getRoom(roomNumber);
        if (room.getCurrentStay() == null) {
            throw new IllegalStateException("An interim invoice is only available for an occupied room.");
        }
        List<InvoiceLine> lines = selectedAddOns == null ? List.of()
                : selectedAddOns.stream().distinct().map(AddOnService::toInvoiceLine).toList();
        return new Invoice(nights, room.getNightlyRate() * nights, lines);
    }

    public void setRoomInMaintenance(int roomNumber, boolean maintenance) {
        Room room = hotel.getRoom(roomNumber);
        if (maintenance) {
            room.markForMaintenance();
        } else {
            room.markAvailable();
        }
    }

    public void setRateForType(String roomType, double nightlyRate) {
        boolean found = false;
        for (Room room : hotel.getRooms()) {
            if (matchesType(room, roomType)) {
                room.setNightlyRate(nightlyRate);
                found = true;
            }
        }
        if (!found) {
            throw new IllegalArgumentException("Choose Standard, Deluxe, or Luxury Suite.");
        }
    }

    public void updateDepartment(Department department, Integer headcount, Double monthlySalary) {
        StaffDepartment roster = hotel.getDepartments().get(department);
        if (roster == null) {
            throw new IllegalArgumentException("Choose a valid staff department.");
        }
        if (headcount != null) {
            roster.setHeadcount(headcount);
        }
        if (monthlySalary != null) {
            roster.setMonthlySalary(monthlySalary);
        }
    }

    public FinancialSummary getFinancialSummary() {
        Map<Department, Double> payroll = new EnumMap<>(Department.class);
        hotel.getDepartments().forEach((department, roster) ->
                payroll.put(department, roster.getMonthlyPayroll()));
        return new FinancialSummary(hotel.getTotalRevenue(), payroll,
                hotel.getFixedExpenses(), hotel.getUtilityExpenses());
    }

    public List<Integer> getVacancyCounts() {
        List<Integer> counts = new ArrayList<>(List.of(0, 0, 0));
        for (Room room : hotel.getRooms()) {
            if (room.getStatus() == RoomStatus.AVAILABLE) {
                int tier = room instanceof StandardRoom ? 0
                        : room instanceof DeluxeRoom ? 1
                        : room instanceof SuiteRoom ? 2 : -1;
                if (tier >= 0) {
                    counts.set(tier, counts.get(tier) + 1);
                }
            }
        }
        return List.copyOf(counts);
    }

    private static boolean matchesType(Room room, String requestedType) {
        if (requestedType == null) {
            return false;
        }
        String normalized = requestedType.trim();
        return room.getRoomType().equalsIgnoreCase(normalized)
                || room instanceof SuiteRoom && "suite".equalsIgnoreCase(normalized);
    }
}
