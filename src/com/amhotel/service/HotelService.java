package com.amhotel.service;

import com.amhotel.model.Department;
import com.amhotel.model.DeluxeRoom;
import com.amhotel.model.FinancialSummary;
import com.amhotel.model.Guest;
import com.amhotel.model.GuestDetailsValidator;
import com.amhotel.model.HotelState;
import com.amhotel.model.Invoice;
import com.amhotel.model.InvoiceLine;
import com.amhotel.model.Room;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.StandardRoom;
import com.amhotel.model.StaffDepartment;
import com.amhotel.model.Stay;
import com.amhotel.model.SuiteRoom;
import com.amhotel.model.UserRole;

import java.time.LocalDate;
import java.time.YearMonth;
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
        String identificationNumber =
                GuestDetailsValidator.normalizeIdentificationSearch(guest.getIdentificationNumber());
        boolean alreadyStaying = hotel.getStayHistory().stream()
                .anyMatch(stay -> stay.isActive()
                        && GuestDetailsValidator.normalizeIdentificationSearch(
                                stay.getGuest().getIdentificationNumber()).equalsIgnoreCase(identificationNumber));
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

    public void rollbackCheckIn(Stay stay) {
        if (stay == null || !stay.isActive()) {
            throw new IllegalStateException("The check-in cannot be rolled back.");
        }
        Room room = hotel.getRoom(stay.getRoomNumber());
        if (room.getCurrentStay() != stay) {
            throw new IllegalStateException("The room no longer contains the check-in being rolled back.");
        }
        room.checkOut();
        if (!hotel.removeStay(stay)) {
            room.checkIn(stay);
            throw new IllegalStateException("The failed check-in was not present in stay history.");
        }
    }

    public Invoice prepareInvoice(int roomNumber, LocalDate checkOutDate, List<InvoiceLine> addOns,
                                  double discountPercent) {
        Room room = hotel.getRoom(roomNumber);
        Stay stay = room.getCurrentStay();
        if (stay == null) {
            throw new IllegalStateException("That room has no active guest.");
        }
        if (checkOutDate == null || checkOutDate.isBefore(stay.getCheckInDate())) {
            throw new IllegalArgumentException("Check-out date cannot be earlier than check-in.");
        }
        int nights = billedNights(stay, checkOutDate);
        double roomCharges = nights * room.getNightlyRate();
        return new Invoice(nights, roomCharges, addOns, discountPercent);
    }

    public Invoice finalizeCheckout(int roomNumber, LocalDate checkOutDate, Invoice invoice,
                                    UserRole activeRole, String approvingAdministrator) {
        return finalizeCheckoutWithApproval(roomNumber, checkOutDate, invoice, activeRole, null);
    }

    public Invoice finalizeCheckoutWithApproval(int roomNumber, LocalDate checkOutDate, Invoice invoice,
                                                UserRole activeRole,
                                                AccountService.AdministratorApproval approval) {
        Room room = hotel.getRoom(roomNumber);
        Stay stay = room.getCurrentStay();
        if (stay == null) {
            throw new IllegalStateException("That room has no active guest.");
        }
        if (checkOutDate == null || checkOutDate.isBefore(stay.getCheckInDate()) || invoice == null) {
            throw new IllegalArgumentException("Check-out date and invoice details are required.");
        }
        if (activeRole == null) {
            throw new IllegalArgumentException("The signed-in user's role is required.");
        }
        if (activeRole == UserRole.RECEPTIONIST && invoice.getDiscountPercent() > 25
                && approval == null) {
            throw new IllegalArgumentException("Discounts above 25% require administrator approval.");
        }
        int nights = billedNights(stay, checkOutDate);
        double roomCharges = nights * room.getNightlyRate();
        if (invoice.getNights() != nights || Double.compare(invoice.getRoomCharges(), roomCharges) != 0) {
            throw new IllegalArgumentException("The invoice preview no longer matches the guest's stay.");
        }
        stay.complete(checkOutDate, invoice);
        room.checkOut();
        hotel.addRevenue(invoice.getTotal());
        return invoice;
    }

    public void persistOrRollback(Runnable persist, Runnable rollback) {
        try {
            persist.run();
        } catch (RuntimeException persistenceFailure) {
            try {
                rollback.run();
            } catch (RuntimeException rollbackFailure) {
                persistenceFailure.addSuppressed(rollbackFailure);
                throw new IllegalStateException(
                        "Saving failed and the in-memory hotel change could not be rolled back.",
                        persistenceFailure);
            }
            throw persistenceFailure;
        }
    }

    public void rollbackCheckout(int roomNumber, Stay stay, Invoice invoice) {
        Room room = hotel.getRoom(roomNumber);
        if (room.getCurrentStay() != null || stay == null || invoice == null) {
            throw new IllegalStateException("The failed checkout cannot be rolled back.");
        }
        stay.reopenAfterFailedSave(invoice);
        room.checkIn(stay);
        hotel.removeRevenue(invoice.getTotal());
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

    private static int billedNights(Stay stay, LocalDate checkOutDate) {
        return (int) Math.max(1, ChronoUnit.DAYS.between(stay.getCheckInDate(), checkOutDate));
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
        return getFinancialSummary(YearMonth.now());
    }

    public FinancialSummary getFinancialSummary(YearMonth period) {
        if (period == null) {
            throw new IllegalArgumentException("A financial summary month is required.");
        }
        double periodRevenue = hotel.getStayHistory().stream()
                .filter(stay -> stay.getCheckOutDate() != null && YearMonth.from(stay.getCheckOutDate()).equals(period))
                .filter(stay -> stay.getInvoice() != null)
                .mapToDouble(stay -> stay.getInvoice().getTotal())
                .sum();
        Map<Department, Double> payroll = new EnumMap<>(Department.class);
        hotel.getDepartments().forEach((department, roster) ->
                payroll.put(department, roster.getMonthlyPayroll()));
        return new FinancialSummary(periodRevenue, payroll,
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
