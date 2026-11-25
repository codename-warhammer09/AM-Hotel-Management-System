package com.amhotel.service;

import java.util.List;

/** Search routes supported by the guest directory. */
public interface Searchable<T> {
    List<T> searchByName(String partialName);

    List<T> searchByIdentification(String exactNumber);
}
