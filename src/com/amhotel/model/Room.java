package com.amhotel.model;

import java.io.Serializable;

/**
 * Shared room behavior; the concrete room classes supply the tier name.
 */
public abstract class Room implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int roomNumber;
    private double nightlyRate;
    private RoomStatus status = RoomStatus.AVAILABLE;
    private Stay currentStay;

    protected Room(int roomNumber, double nightlyRate) {
        if (roomNumber < 1 || !Double.isFinite(nightlyRate) || nightlyRate <= 0) {
            throw new IllegalArgumentException("Room number and nightly rate must be positive.");
        }
        this.roomNumber = roomNumber;
        this.nightlyRate = nightlyRate;
    }

    public abstract String getRoomType();

    public int getRoomNumber() {
        return roomNumber;
    }

    public double getNightlyRate() {
        return nightlyRate;
    }

    public void setNightlyRate(double nightlyRate) {
        if (!Double.isFinite(nightlyRate) || nightlyRate <= 0) {
            throw new IllegalArgumentException("Nightly rate must be greater than zero.");
        }
        this.nightlyRate = nightlyRate;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public Stay getCurrentStay() {
        return currentStay;
    }

    public void checkIn(Stay stay) {
        if (status != RoomStatus.AVAILABLE) {
            throw new IllegalStateException("Only an available room can be assigned.");
        }
        if (stay == null || stay.getRoomNumber() != roomNumber) {
            throw new IllegalArgumentException("The stay must belong to this room.");
        }
        currentStay = stay;
        status = RoomStatus.OCCUPIED;
    }

    public Stay checkOut() {
        if (status != RoomStatus.OCCUPIED || currentStay == null) {
            throw new IllegalStateException("This room has no active guest.");
        }
        Stay completedStay = currentStay;
        currentStay = null;
        status = RoomStatus.AVAILABLE;
        return completedStay;
    }

    public void markForMaintenance() {
        if (status == RoomStatus.OCCUPIED) {
            throw new IllegalStateException("An occupied room cannot be put into maintenance.");
        }
        status = RoomStatus.MAINTENANCE;
    }

    public void markAvailable() {
        if (status == RoomStatus.OCCUPIED) {
            throw new IllegalStateException("Check the guest out before changing room status.");
        }
        status = RoomStatus.AVAILABLE;
    }
}
