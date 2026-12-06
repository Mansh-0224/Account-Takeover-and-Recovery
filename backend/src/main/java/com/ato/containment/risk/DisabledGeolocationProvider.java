package com.ato.containment.risk;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Safe default: no location inference or external network request. */
@Component
@ConditionalOnMissingBean(GeolocationProvider.class)
public class DisabledGeolocationProvider implements GeolocationProvider {
    @Override public Optional<GeoLocation> lookup(String ipAddress) { return Optional.empty(); }
}
