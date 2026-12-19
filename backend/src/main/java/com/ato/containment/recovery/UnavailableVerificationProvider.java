package com.ato.containment.recovery;

import com.ato.containment.model.User;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Fails closed in production until a real recovery delivery provider is configured.
 * A request must not move an account into recovery when no code can reach its owner.
 */
@Component
@Profile("prod")
public class UnavailableVerificationProvider implements VerificationProvider {

    @Override
    public DeliveryResult deliver(User user, String rawCode) {
        return new DeliveryResult(false, null);
    }
}
