package com.ato.containment.risk;

import com.ato.containment.model.EventType;
import com.ato.containment.model.SecurityEvent;
import com.ato.containment.model.Severity;
import com.ato.containment.repository.SecurityEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reproducible synthetic scenario check for the advisory temporal model.
 * These cases are functional probes, not a real-world accuracy benchmark.
 */
class BehavioralAnomalySyntheticEvaluationTest {

    @Test
    void reportsSyntheticTemporalScenarioConfusionMatrix() {
        int truePositive = 0;
        int falseNegative = 0;
        int trueNegative = 0;
        int falsePositive = 0;
        int readyPredictions = 0;

        for (int account = 0; account < 1; account++) {
            int usualHour = 8 + account % 8;
            Instant usualNextLogin = Instant.parse("2026-01-05T00:00:00Z")
                    .plus(account % 5, ChronoUnit.DAYS).plus(usualHour, ChronoUnit.HOURS);
            List<SecurityEvent> history = weeklyHistory(usualNextLogin.minus(7, ChronoUnit.DAYS));

            for (Scenario scenario : List.of(
                    new Scenario(false, usualNextLogin),
                    new Scenario(true, usualNextLogin.plus(8, ChronoUnit.HOURS)))) {
                SecurityEventRepository repository = (SecurityEventRepository) Proxy.newProxyInstance(
                        SecurityEventRepository.class.getClassLoader(),
                        new Class<?>[]{SecurityEventRepository.class},
                        (proxy, method, arguments) -> {
                            if (method.getName().equals(
                                    "findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc")) {
                                return history;
                            }
                            throw new UnsupportedOperationException("Unexpected repository call: " + method.getName());
                        });
                BehavioralAnomalyModel model = new BehavioralAnomalyModel(repository, true, 20, 100, 75,
                        Clock.fixed(scenario.loginTime(), ZoneOffset.UTC));

                var prediction = model.predict("synthetic-tenant", "synthetic-user-" + account,
                        "synthetic-device", "192.0.2.10");
                assertThat(prediction.modelReady()).isTrue();
                readyPredictions++;
                if (scenario.attackLabel()) {
                    if (prediction.anomalous()) truePositive++;
                    else falseNegative++;
                } else {
                    if (prediction.anomalous()) falsePositive++;
                    else trueNegative++;
                }
            }
        }

        double precision = ratio(truePositive, truePositive + falsePositive);
        double recall = ratio(truePositive, truePositive + falseNegative);
        double f1 = ratio(2 * precision * recall, precision + recall);
        double falsePositiveRate = ratio(falsePositive, falsePositive + trueNegative);
        System.out.printf("Synthetic temporal scenario check (not real-world accuracy): cases=%d, ready=%d, TP=%d, FP=%d, TN=%d, FN=%d, precision=%.3f, recall=%.3f, F1=%.3f, FPR=%.3f%n",
                truePositive + falsePositive + trueNegative + falseNegative, readyPredictions,
                truePositive, falsePositive, trueNegative, falseNegative,
                precision, recall, f1, falsePositiveRate);

        assertThat(readyPredictions).isEqualTo(2);
    }

    private static List<SecurityEvent> weeklyHistory(Instant latest) {
        List<SecurityEvent> rows = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            SecurityEvent event = new SecurityEvent();
            event.setEventType(EventType.LOGIN_SUCCESS);
            event.setSeverity(Severity.INFO);
            event.setDevice("synthetic-device");
            event.setIp("192.0.2.10");
            event.setDescription("Login succeeded.");
            Instant timestamp = latest.minus(7L * i, ChronoUnit.DAYS);
            ReflectionTestUtils.setField(event, "timestamp", timestamp);
            rows.add(event);
        }
        return rows;
    }

    private static double ratio(double numerator, double denominator) {
        return denominator == 0 ? 0 : numerator / denominator;
    }

    private record Scenario(boolean attackLabel, Instant loginTime) { }
}
