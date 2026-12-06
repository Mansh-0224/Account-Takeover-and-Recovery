package com.ato.containment.incident;

import com.ato.containment.exception.ForbiddenException;
import com.ato.containment.exception.ResourceNotFoundException;
import com.ato.containment.model.Incident;
import com.ato.containment.model.IncidentSeverity;
import com.ato.containment.model.IncidentType;
import com.ato.containment.model.Tenant;
import com.ato.containment.model.User;
import com.ato.containment.model.UserStatus;
import com.ato.containment.repository.UserRepository;
import com.ato.containment.security.AuthenticatedUser;
import com.ato.containment.service.SecurityEventService;
import com.ato.containment.service.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManualContainmentTest {

    private UserRepository userRepository;
    private SessionService sessionService;
    private SecurityEventService securityEventService;
    private IncidentService incidentService;
    private ContainmentService containmentService;
    private User target;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        sessionService = mock(SessionService.class);
        securityEventService = mock(SecurityEventService.class);
        incidentService = mock(IncidentService.class);
        containmentService = new ContainmentService(userRepository, sessionService, securityEventService, incidentService);

        target = new User();
        target.setTenant(new Tenant("Tenant A", "tenant-a"));
        target.setStatus(UserStatus.ACTIVE);
        when(userRepository.findByIdAndTenantId(target.getId(), target.getTenant().getId()))
                .thenReturn(Optional.of(target));
        when(incidentService.recordAccountTakeoverSignal(target.getTenant().getId(), target.getId(),
                IncidentType.ACCOUNT_TAKEOVER, IncidentSeverity.HIGH, 0,
                "Manual account containment initiated by administrator admin-a."))
                .thenReturn(new Incident());
    }

    @Test
    void tenantAdminContainsSameTenantAccountAndRevokesSessions() {
        AuthenticatedUser admin = new AuthenticatedUser("admin-a", target.getTenant().getId(), "TENANT_ADMIN", "session-a");

        containmentService.containManually(admin, target.getId(), "127.0.0.1", "device-a");

        assertThat(target.getStatus()).isEqualTo(UserStatus.CONTAINED);
        verify(sessionService).revokeAllForUser(target.getId(), null);
        verify(userRepository).save(target);
        verify(incidentService).markContained(org.mockito.ArgumentMatchers.any(Incident.class));
    }

    @Test
    void regularUserCannotContainAnAccount() {
        AuthenticatedUser user = new AuthenticatedUser("user-a", target.getTenant().getId(), "USER", "session-a");

        assertThatThrownBy(() -> containmentService.containManually(user, target.getId(), null, null))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void accountFromAnotherTenantIsNotFound() {
        AuthenticatedUser admin = new AuthenticatedUser("admin-a", "different-tenant", "TENANT_ADMIN", "session-a");

        assertThatThrownBy(() -> containmentService.containManually(admin, target.getId(), null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
