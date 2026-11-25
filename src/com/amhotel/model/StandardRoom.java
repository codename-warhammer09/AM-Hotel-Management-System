package com.amhotel.model;

/** Entry-tier room in the AM Hotel inventory. */
public final class StandardRoom extends Room {
    private static final long serialVersionUID = 1L;

    public StandardRoom(int roomNumber, double nightlyRate) {
        super(roomNumber, nightlyRate);
    }

    @Override
    public String getRoomType() {
        return "Standard";
    }
}
