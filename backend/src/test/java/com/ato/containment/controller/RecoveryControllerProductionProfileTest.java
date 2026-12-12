package com.ato.containment.controller;

import com.ato.containment.dto.RecoveryRequestInput;
import com.ato.containment.dto.RecoveryRequestResponse;
import com.ato.containment.model.RecoveryRequest;
import com.ato.containment.recovery.RecoveryService;
import com.ato.containment.security.CurrentSessionResolver;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecoveryControllerProductionProfileTest {

    @Test
    void productionProfileNeverReturnsTestCode_evenWhenFlagIsEnabled() {
        RecoveryService recoveryService = mock(RecoveryService.class);
        CurrentSessionResolver sessionResolver = mock(CurrentSessionResolver.class);
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        RecoveryRequest request = new RecoveryRequest();
        request.setExpiresAt(Instant.now().plusSeconds(900));
        when(recoveryService.request(any(), any(), any()))
                .thenReturn(Optional.of(new RecoveryService.StartResult(request, "123456")));
        RecoveryController controller = new RecoveryController(recoveryService, sessionResolver, true, environment);

        RecoveryRequestResponse response = controller.request(
                new RecoveryRequestInput("user@example.com"), new MockHttpServletRequest());

        assertThat(response.requestId()).isNull();
        assertThat(response.testModeCode()).isNull();
    }
}
