package com.ato.containment.risk;

import com.ato.containment.model.SecurityEvent;
import com.ato.containment.repository.SecurityEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BehavioralAnomalyModelTest {
    @Mock SecurityEventRepository repository;
    private BehavioralAnomalyModel model;

    @BeforeEach void setUp() { model = new BehavioralAnomalyModel(repository, true, 5, 0.75); }

    @Test void insufficientHistory_isUnavailable() {
        history(4);
        var result = model.predict("tenant-a", "user-a", "device-a", "10.0.0.1");
        assertThat(result.modelReady()).isFalse();
        assertThat(result.status()).isEqualTo("insufficient_history");
    }

    @Test void suspiciousSuccessfulLoginsAreExcludedFromTrustedTraining() {
        List<SecurityEvent> rows = new ArrayList<>(cleanHistory(6));
        rows.get(0).setDescription("Login succeeded with risk signals.");
        when(repository.findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc(
                anyString(), anyString(), any(), any())).thenReturn(rows);
        var result = model.predict("tenant-a", "user-a", "device-a", "10.0.0.1");
        assertThat(result.modelReady()).isTrue();
        assertThat(result.trainingSamples()).isEqualTo(5);
    }

    @Test void familiarDeviceAndNetworkHaveNoFrequencyDeviation() {
        history(20);
        var result = model.predict("tenant-a", "user-a", "device-a", "10.0.0.1");
        assertThat(result.modelReady()).isTrue();
        assertThat(result.behavioralDeviationScore()).isZero();
        assertThat(result.anomalyScore()).isBetween(0, 100);
    }

    @Test void unseenDeviceAndNetworkAreExposedAsFeaturesWithoutCallingThemProbabilities() {
        history(20);
        var result = model.predict("tenant-a", "user-a", "new-device", "203.0.113.8");
        assertThat(result.modelReady()).isTrue();
        assertThat(result.behavioralDeviationScore()).isEqualTo(100);
        assertThat(result.featureRarity()).containsEntry("device", 100).containsEntry("network", 100);
    }

    @Test void oneUnfamiliarFeatureHasLowerDeviationThanTwo() {
        history(20);
        var oneNew = model.predict("tenant-a", "user-a", "new-device", "10.0.0.1");
        var bothNew = model.predict("tenant-a", "user-a", "new-device", "203.0.113.8");
        assertThat(oneNew.behavioralDeviationScore()).isEqualTo(50);
        assertThat(bothNew.behavioralDeviationScore()).isEqualTo(100);
    }

    @Test void temporalPredictionIsReproducibleWithDeterministicClock() {
        Instant latestLogin = Instant.parse("2026-01-05T09:00:00Z");
        List<SecurityEvent> rows = java.util.stream.IntStream.range(0, 30).mapToObj(i -> {
            SecurityEvent event = new SecurityEvent();
            event.setDevice("device-a");
            event.setIp("10.0.0.1");
            event.setDescription("Login succeeded.");
            ReflectionTestUtils.setField(event, "timestamp", latestLogin.minus(7L * i, ChronoUnit.DAYS));
            return event;
        }).toList();
        when(repository.findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc(
                anyString(), anyString(), any(), any())).thenReturn(rows);

        BehavioralAnomalyModel fixedClockModel = new BehavioralAnomalyModel(repository, true, 5, 100, 75,
                Clock.fixed(latestLogin.plus(7, ChronoUnit.DAYS).plus(5, ChronoUnit.MINUTES), ZoneOffset.UTC));

        var firstPrediction = fixedClockModel.predict("tenant-a", "user-a", "device-a", "10.0.0.1");
        var repeatedPrediction = fixedClockModel.predict("tenant-a", "user-a", "device-a", "10.0.0.1");

        assertThat(firstPrediction.modelReady()).isTrue();
        assertThat(repeatedPrediction).isEqualTo(firstPrediction);
    }

    @Test void disabledModelDoesNotReadHistory() {
        BehavioralAnomalyModel disabled = new BehavioralAnomalyModel(repository, false, 5, 0.75);
        assertThat(disabled.predict("tenant-a", "user-a", "device-a", "10.0.0.1").modelReady()).isFalse();
        verifyNoInteractions(repository);
    }

    @Test void historyLookupFailureLeavesModelUnavailableForDeterministicFallback() {
        when(repository.findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc(
                "tenant-a", "user-a", com.ato.containment.model.EventType.LOGIN_SUCCESS,
                com.ato.containment.model.Severity.INFO))
                .thenThrow(new IllegalStateException("database unavailable"));

        var result = model.predict("tenant-a", "user-a", "device-a", "10.0.0.1");

        assertThat(result.modelReady()).isFalse();
        assertThat(result.anomalous()).isFalse();
        assertThat(result.status()).isEqualTo("model_unavailable");
    }

    private void history(int count) {
        when(repository.findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc(
                anyString(), anyString(), any(), any())).thenReturn(cleanHistory(count));
    }

    private List<SecurityEvent> cleanHistory(int count) {
        return java.util.stream.IntStream.range(0, count).mapToObj(i -> {
            SecurityEvent event = new SecurityEvent();
            event.setDevice("device-a"); event.setIp("10.0.0.1"); event.setDescription("Login succeeded.");
            return event;
        }).toList();
    }
}
