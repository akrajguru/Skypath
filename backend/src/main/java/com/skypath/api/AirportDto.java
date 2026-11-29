package com.skypath.api;

import com.skypath.domain.Airport;

public record AirportDto(String code, String name, String city, String country, String timezone) {

    static AirportDto from(Airport a) {
        return new AirportDto(a.code(), a.name(), a.city(), a.country(), a.timezone().getId());
    }
}
