package com.ato.containment.security;

import com.ato.containment.exception.UnauthorizedException;
import com.ato.containment.model.Role;
import com.ato.containment.model.Session;
import com.ato.containment.model.SessionStatus;
import com.ato.containment.model.Tenant;
import com.ato.containment.model.User;
import com.ato.containment.risk.TokenReplayDetector;
import com.ato.containment.service.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrentSessionResolverTest {

    @Mock
    private SessionService sessionService;
    @Mock
    private TokenReplayDetector tokenReplayDetector;

    private CurrentSessionResolver resolver;
    private Session session;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        resolver = new CurrentSessionResolver(sessionService, tokenReplayDetector);
        Tenant tenant = new Tenant("Tenant A", "tenant-a");
        User user = new User();
        user.setTenant(tenant);
        user.setRole(new Role("USER", "Normal user"));
        session = new Session();
        session.setUser(user);
        session.setTenantId(tenant.getId());
        session.setStatus(SessionStatus.ACTIVE);
        session.setLastSeen(Instant.now().minusSeconds(30));

        request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer test-token");
        request.addHeader("X-Device-Id", "new-device");
        request.setRemoteAddr("203.0.113.4");
        when(sessionService.resolveForAuthentication("test-token")).thenReturn(Optional.of(session));
    }

    @Test
    void replayCheckRunsBeforeActivityAndContextAreUpdated() {
        when(tokenReplayDetector.checkAndHandle(session, "new-device", "203.0.113.4")).thenReturn(false);

        AuthenticatedUser result = resolver.require(request);

        assertThat(result.sessionId()).isEqualTo(session.getId());
        InOrder order = inOrder(sessionService, tokenReplayDetector);
        order.verify(sessionService).resolveForAuthentication("test-token");
        order.verify(tokenReplayDetector).checkAndHandle(session, "new-device", "203.0.113.4");
        order.verify(sessionService).recordAuthenticatedUse(session, "new-device", "203.0.113.4");
    }

    @Test
    void replayedRequestIsRejectedWithoutRefreshingSession() {
        when(tokenReplayDetector.checkAndHandle(session, "new-device", "203.0.113.4")).thenReturn(true);

        assertThatThrownBy(() -> resolver.require(request)).isInstanceOf(UnauthorizedException.class);
        verify(sessionService, never()).recordAuthenticatedUse(session, "new-device", "203.0.113.4");
    }
}
