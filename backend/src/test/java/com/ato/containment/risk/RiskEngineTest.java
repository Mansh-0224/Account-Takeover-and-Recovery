package com.ato.containment.risk;

import com.ato.containment.model.RiskLevel;
import com.ato.containment.model.RiskSignal;
import com.ato.containment.model.SessionStatus;
import com.ato.containment.model.Tenant;
import com.ato.containment.model.User;
import com.ato.containment.repository.SessionRepository;
import com.ato.containment.repository.SecurityEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class RiskEngineTest {

    @Mock
    private SessionRepository sessionRepository;
    @Mock
    private SecurityEventRepository securityEventRepository;

    private RiskEngine riskEngine;
    private User user;

    @BeforeEach
    void setUp() {
        riskEngine = new RiskEngine(sessionRepository,
                new BehavioralAnomalyModel(securityEventRepository, true, 5, 0.75));

        Tenant tenant = new Tenant("Tenant A", "tenant-a");
        user = new User();
        user.setTenant(tenant);
        user.setEmail("person@tenant-a.example");
        user.setFailedLoginCount(0);
        user.setPasswordChangedAt(Instant.now().minusSeconds(3600)); // an hour ago, not "recent"
    }

    @Test
    void cleanLogin_knownDevice_noFailedAttempts_scoresLow() {
        when(sessionRepository.existsByUserIdAndDeviceId(user.getId(), "known-device")).thenReturn(true);
        when(sessionRepository.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE)).thenReturn(0L);

        RiskEngine.Result result = riskEngine.assessLogin(user, "known-device", "1.2.3.4", "London, UK");

        assertThat(result.score()).isZero();
        assertThat(result.level()).isEqualTo(RiskLevel.LOW);
        assertThat(result.signals()).isEmpty();
    }

    @Test
    void newDeviceAlone_remainsLowAndClientLocationIsIgnored() {
        when(sessionRepository.existsByUserIdAndDeviceId(user.getId(), "brand-new-device")).thenReturn(false);
        when(sessionRepository.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE)).thenReturn(0L);

        RiskEngine.Result result = riskEngine.assessLogin(user, "brand-new-device", "9.9.9.9", "Lagos, NG");

        assertThat(result.score()).isEqualTo(14);
        assertThat(result.level()).isEqualTo(RiskLevel.LOW);
        assertThat(result.signals()).containsExactly(RiskSignal.NEW_DEVICE);
    }

    @Test
    void manySignalsAtOnce_scoresHigh() {
        user.setFailedLoginCount(3);
        user.setPasswordChangedAt(Instant.now().minusSeconds(60));
        when(sessionRepository.existsByUserIdAndDeviceId(user.getId(), "brand-new-device")).thenReturn(false);
        when(sessionRepository.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE)).thenReturn(3L);

        RiskEngine.Result result = riskEngine.assessLogin(user, "brand-new-device", "9.9.9.9", "Lagos, NG");

        assertThat(result.ruleBasedScore()).isEqualTo(95);
        assertThat(result.score()).isGreaterThanOrEqualTo(60);
        assertThat(result.level()).isEqualTo(RiskLevel.HIGH);
        assertThat(result.decision()).isEqualTo(com.ato.containment.model.RiskDecision.BLOCK);
    }

    @Test
    void recentPasswordChange_addsSignal() {
        user.setPasswordChangedAt(Instant.now().minusSeconds(60)); // 1 minute ago -- within the window
        when(sessionRepository.existsByUserIdAndDeviceId(user.getId(), "known-device")).thenReturn(true);
        // location is null below, so existsByUserIdAndLocation is never called -- no stub needed for it.
        when(sessionRepository.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE)).thenReturn(0L);

        RiskEngine.Result result = riskEngine.assessLogin(user, "known-device", "1.2.3.4", null);

        assertThat(result.signals()).contains(RiskSignal.PASSWORD_CHANGED);
        assertThat(result.score()).isEqualTo(21);
    }

    @Test
    void thresholdBoundaries_classifyCorrectly() {
        assertThat(RiskEngine.classify(0)).isEqualTo(RiskLevel.LOW);
        assertThat(RiskEngine.classify(29)).isEqualTo(RiskLevel.LOW);
        assertThat(RiskEngine.classify(30)).isEqualTo(RiskLevel.MEDIUM);
        assertThat(RiskEngine.classify(59)).isEqualTo(RiskLevel.MEDIUM);
        assertThat(RiskEngine.classify(60)).isEqualTo(RiskLevel.HIGH);
        assertThat(RiskEngine.classify(100)).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void sameConditionEvaluatedOnce_signalNeverDuplicated() {
        // Even though NEW_DEVICE's condition could theoretically be checked
        // more than once in a naive implementation, the engine uses a Set and
        // evaluates each rule exactly once -- this asserts the outcome stays
        // a single instance of the signal, never appearing twice.
        when(sessionRepository.existsByUserIdAndDeviceId(user.getId(), "brand-new-device")).thenReturn(false);
        // location is null below, so existsByUserIdAndLocation is never called -- no stub needed for it.
        when(sessionRepository.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE)).thenReturn(0L);

        RiskEngine.Result result = riskEngine.assessLogin(user, "brand-new-device", "1.2.3.4", null);

        long newDeviceCount = result.signals().stream().filter(s -> s == RiskSignal.NEW_DEVICE).count();
        assertThat(newDeviceCount).isEqualTo(1);
    }

    @Test
    void tokenReplaySignal_scoresFiftyAndIsMedium() {
        RiskEngine.Result result = riskEngine.assessTokenReplay();

        assertThat(result.score()).isEqualTo(50);
        assertThat(result.level()).isEqualTo(RiskLevel.MEDIUM); // per the given thresholds: 50 falls in 30-59
        assertThat(result.signals()).containsExactly(RiskSignal.TOKEN_REPLAY);
    }

    @Test
    void shadowMode_recordsModelSignalButExcludesItFromEnforcementScore() {
        BehavioralAnomalyModel model = mock(BehavioralAnomalyModel.class);
        when(model.predict(user.getTenant().getId(), user.getId(), "known-device", "1.2.3.4"))
                .thenReturn(new BehavioralAnomalyModel.PredictionResult(100, 0, true, true,
                        BehavioralAnomalyModel.MODEL_VERSION, null, 20, Map.of("device", 0, "network", 0)));
        RiskEngine shadowEngine = new RiskEngine(sessionRepository, model,
                0.70, 0.20, 0.10, true, false);
        when(sessionRepository.existsByUserIdAndDeviceId(user.getId(), "known-device")).thenReturn(true);
        when(sessionRepository.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE)).thenReturn(0L);

        RiskEngine.Result result = shadowEngine.assessLogin(user, "known-device", "1.2.3.4", null);

        assertThat(result.behavioralAnomalyScore()).isEqualTo(100);
        assertThat(result.signals()).contains(RiskSignal.BEHAVIORAL_ANOMALY);
        assertThat(result.score()).isZero();
        assertThat(result.decision()).isEqualTo(com.ato.containment.model.RiskDecision.ALLOW);
        assertThat(result.explanation()).contains("excluded while shadow mode is active");
    }
}
