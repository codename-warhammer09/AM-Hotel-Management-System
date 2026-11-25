package com.amhotel.model;

/** Highest-tier room in the AM Hotel inventory. */
public final class SuiteRoom extends Room {
    private static final long serialVersionUID = 1L;

    public SuiteRoom(int roomNumber, double nightlyRate) {
        super(roomNumber, nightlyRate);
    }

    @Override
    public String getRoomType() {
        return "Luxury Suite";
    }
}
