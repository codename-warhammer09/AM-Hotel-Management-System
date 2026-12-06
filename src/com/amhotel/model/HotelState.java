package com.amhotel.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The hotel's saved working record: rooms, stays, staffing, and the running ledger.
 */
public final class HotelState implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int ROOM_COUNT = 100;

    private final ArrayList<Room> rooms = new ArrayList<>();
    private final ArrayList<Stay> stayHistory = new ArrayList<>();
    private final EnumMap<Department, StaffDepartment> departments = new EnumMap<>(Department.class);
    private double totalRevenue;
    private double fixedExpenses = 120_000;
    private double utilityExpenses = 75_000;

    public HotelState() {
        // Start with the project's room mix and operating figures.
        for (int number = 1; number <= ROOM_COUNT; number++) {
            if (number <= 50) {
                rooms.add(new StandardRoom(number, 2_000));
            } else if (number <= 80) {
                rooms.add(new DeluxeRoom(number, 3_500));
            } else {
                rooms.add(new SuiteRoom(number, 5_500));
            }
        }
        for (Department department : Department.values()) {
            departments.put(department, new StaffDepartment(department,
                    department.getDefaultHeadcount(), department.getDefaultSalary()));
        }
    }

    public List<Room> getRooms() {
        return Collections.unmodifiableList(rooms);
    }

    public Room getRoom(int roomNumber) {
        if (roomNumber < 1 || roomNumber > rooms.size()) {
            throw new IllegalArgumentException("Room number must be between 1 and " + rooms.size() + ".");
        }
        return rooms.get(roomNumber - 1);
    }

    public List<Stay> getStayHistory() {
        return Collections.unmodifiableList(stayHistory);
    }

    public void addStay(Stay stay) {
        if (stay == null) {
            throw new IllegalArgumentException("A stay is required.");
        }
        stayHistory.add(stay);
    }

    public boolean removeStay(Stay stay) {
        return stay != null && stayHistory.remove(stay);
    }

    public Map<Department, StaffDepartment> getDepartments() {
        return Collections.unmodifiableMap(departments);
    }

    public double getTotalRevenue() {
        return totalRevenue;
    }

    public void addRevenue(double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Revenue cannot be negative.");
        }
        double updatedRevenue = totalRevenue + amount;
        if (!Double.isFinite(updatedRevenue)) {
            throw new IllegalArgumentException("Total revenue must remain a finite amount.");
        }
        totalRevenue = updatedRevenue;
    }

    public void removeRevenue(double amount) {
        if (!Double.isFinite(amount) || amount < 0 || amount > totalRevenue) {
            throw new IllegalArgumentException("Revenue adjustment is invalid.");
        }
        totalRevenue -= amount;
    }

    public double getFixedExpenses() {
        return fixedExpenses;
    }

    public void setFixedExpenses(double fixedExpenses) {
        this.fixedExpenses = requireExpense(fixedExpenses);
    }

    public double getUtilityExpenses() {
        return utilityExpenses;
    }

    public void setUtilityExpenses(double utilityExpenses) {
        this.utilityExpenses = requireExpense(utilityExpenses);
    }

    private static double requireExpense(double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Expenses cannot be negative.");
        }
        return amount;
    }
}
