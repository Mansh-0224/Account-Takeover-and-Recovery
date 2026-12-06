package com.ato.containment.risk;

import java.util.Optional;

/** Optional adapter for a trusted geolocation source. Raw IPs are never interpreted as geography. */
public interface GeolocationProvider {
    Optional<GeoLocation> lookup(String ipAddress);

    record GeoLocation(String countryCode, String regionCode) { }
}
