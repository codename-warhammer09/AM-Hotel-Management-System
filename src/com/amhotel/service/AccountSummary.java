package com.amhotel.service;

import com.amhotel.model.UserRole;

/** Public account metadata used by administrator performance reports. */
public record AccountSummary(int serialNumber, String username, UserRole role) {
}
