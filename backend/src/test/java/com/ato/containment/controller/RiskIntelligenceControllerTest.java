package com.ato.containment.controller;

import com.ato.containment.exception.ForbiddenException;
import com.ato.containment.exception.ResourceNotFoundException;
import com.ato.containment.model.User;
import com.ato.containment.repository.SecurityEventRepository;
import com.ato.containment.repository.UserRepository;
import com.ato.containment.risk.BehavioralAnomalyModel;
import com.ato.containment.security.AuthenticatedUser;
import com.ato.containment.security.CurrentSessionResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskIntelligenceControllerTest {
    @Mock CurrentSessionResolver sessions;
    @Mock UserRepository users;
    @Mock SecurityEventRepository events;
    private BehavioralAnomalyModel model;
    private RiskIntelligenceController controller;
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach void setUp() {
        model = mock(BehavioralAnomalyModel.class);
        controller = new RiskIntelligenceController(sessions, users, model, true, 20, 75);
    }

    @Test void ordinaryUserCannotReadModelHealth() {
        when(sessions.require(request)).thenReturn(new AuthenticatedUser("user-a", "tenant-a", "USER", "session-a"));
        assertThatThrownBy(() -> controller.health(request)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(model);
    }

    @Test void profileLookupIsTenantScopedBeforeModelAccess() {
        when(sessions.require(request)).thenReturn(new AuthenticatedUser("admin-a", "tenant-a", "TENANT_ADMIN", "session-a"));
        when(users.findByIdAndTenantId("user-b", "tenant-a")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.profile(request, "user-b")).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(model);
    }

    @Test void sameTenantAdminCanReadProfile() {
        when(sessions.require(request)).thenReturn(new AuthenticatedUser("admin-a", "tenant-a", "TENANT_ADMIN", "session-a"));
        when(users.findByIdAndTenantId("user-a", "tenant-a")).thenReturn(Optional.of(new User()));
        when(model.profile("tenant-a", "user-a")).thenReturn(new BehavioralAnomalyModel.ProfileSummary(
                BehavioralAnomalyModel.MODEL_VERSION, true, 9, 20, false, 1, 2, null, null));
        assertThat(controller.profile(request, "user-a").trainingSamples()).isEqualTo(9);
        verify(model).profile("tenant-a", "user-a");
    }
}
