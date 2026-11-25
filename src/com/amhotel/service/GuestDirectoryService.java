package com.amhotel.service;

import com.amhotel.model.HotelState;
import com.amhotel.model.Stay;

import java.util.List;
import java.util.Locale;

/**
 * Searches the same stay history for both current guests and completed visits.
 */
public final class GuestDirectoryService implements Searchable<Stay> {
    private final HotelState hotel;

    public GuestDirectoryService(HotelState hotel) {
        this.hotel = hotel;
    }

    @Override
    public List<Stay> searchByName(String partialName) {
        String query = partialName == null ? "" : partialName.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return List.of();
        }
        return hotel.getStayHistory().stream()
                .filter(stay -> stay.getGuest().getFullName().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    @Override
    public List<Stay> searchByIdentification(String exactNumber) {
        if (exactNumber == null || exactNumber.isBlank()) {
            return List.of();
        }
        return hotel.getStayHistory().stream()
                .filter(stay -> stay.getGuest().getIdentificationNumber()
                        .equalsIgnoreCase(exactNumber.trim()))
                .toList();
    }
}
