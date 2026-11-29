package com.skypath.domain;

import java.time.ZoneId;

/**
 * An airport from the dataset. The {@link ZoneId} is resolved once at load time so that every
 * duration calculation downstream works with real instants rather than local wall-clock times.
 */
public record Airport(String code, String name, String city, String country, ZoneId timezone) {

    public boolean sameCountryAs(Airport other) {
        return country.equals(other.country);
    }
}
