package com.amhotel.model;

/** Mid-tier room in the AM Hotel inventory. */
public final class DeluxeRoom extends Room {
    private static final long serialVersionUID = 1L;

    public DeluxeRoom(int roomNumber, double nightlyRate) {
        super(roomNumber, nightlyRate);
    }

    @Override
    public String getRoomType() {
        return "Deluxe";
    }
}
