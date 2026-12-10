package com.ato.containment.risk;

import com.ato.containment.model.EventType;
import com.ato.containment.model.SecurityEvent;
import com.ato.containment.model.Severity;
import com.ato.containment.repository.SecurityEventRepository;
import org.tribuo.Model;
import org.tribuo.MutableDataset;
import org.tribuo.Prediction;
import org.tribuo.anomaly.AnomalyFactory;
import org.tribuo.anomaly.Event;
import org.tribuo.anomaly.liblinear.LibLinearAnomalyTrainer;
import org.tribuo.impl.ArrayExample;
import org.tribuo.provenance.SimpleDataSourceProvenance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Function;

/** Per-tenant, per-account unsupervised one-class SVM over clean login history. */
@Component
public class BehavioralAnomalyModel {
    public static final String MODEL_VERSION = "account-ocsvm-v1";
    private static final String[] FEATURES = {"hour_cos", "hour_sin", "login_gap", "weekday_cos", "weekday_sin"};

    private final SecurityEventRepository events;
    private final boolean enabled;
    private final int minimumSamples;
    private final int profileWindow;
    private final double threshold;
    private final Clock clock;

    @Autowired
    public BehavioralAnomalyModel(SecurityEventRepository events,
                                  @Value("${app.risk.ml.enabled:true}") boolean enabled,
                                  @Value("${app.risk.ml.minimum-training-samples:20}") int minimumSamples,
                                  @Value("${app.risk.ml.profile-window:100}") int profileWindow,
                                  @Value("${app.risk.ml.anomaly-score-threshold:75}") double threshold) {
        this(events, enabled, minimumSamples, profileWindow, threshold, Clock.systemUTC());
    }

    BehavioralAnomalyModel(SecurityEventRepository events, boolean enabled, int minimumSamples,
                           int profileWindow, double threshold, Clock clock) {
        if (minimumSamples < 5 || profileWindow < minimumSamples)
            throw new IllegalArgumentException("ML history must hold at least five clean samples.");
        if (threshold <= 0 || threshold > 100)
            throw new IllegalArgumentException("ML anomaly threshold must be in (0,100].");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = events;
        this.enabled = enabled;
        this.minimumSamples = minimumSamples;
        this.profileWindow = profileWindow;
        this.threshold = threshold;
    }

    /** Backward-compatible constructor for focused tests and existing callers. */
    public BehavioralAnomalyModel(SecurityEventRepository events, boolean enabled, int minimumSamples, double threshold) {
        this(events, enabled, minimumSamples, 100,
                (int) Math.round(threshold <= 1.0 ? threshold * 100 : threshold), Clock.systemUTC());
    }

    public PredictionResult predict(String tenantId, String userId, String deviceId, String ipAddress) {
        if (!enabled) return PredictionResult.unavailable("disabled");
        try {
            List<SecurityEvent> history = events
                    .findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc(
                            tenantId, userId, EventType.LOGIN_SUCCESS, Severity.INFO)
                    .stream().filter(BehavioralAnomalyModel::trustedLogin).limit(profileWindow).toList();
            if (history.size() < minimumSamples) return PredictionResult.unavailable("insufficient_history");

            List<SecurityEvent> chronological = new ArrayList<>(history);
            Collections.reverse(chronological);
            Map<String, Long> deviceCounts = counts(chronological, SecurityEvent::getDevice);
            Map<String, Long> ipCounts = counts(chronological, SecurityEvent::getIp);
            AnomalyFactory outputFactory = new AnomalyFactory();
            MutableDataset<Event> training = new MutableDataset<>(
                    new SimpleDataSourceProvenance("Trusted successful login history", outputFactory), outputFactory);
            for (int i = 0; i < chronological.size(); i++) {
                training.add(example(Event.EventType.EXPECTED,
                        features(chronological.get(i).getTimestamp(), previousTimestamp(chronological, i))));
            }
            Model<Event> model = new LibLinearAnomalyTrainer(0.05).train(training);
            Instant latest = chronological.get(chronological.size() - 1).getTimestamp();
            Prediction<Event> prediction = model.predict(example(Event.EventType.EXPECTED,
                    features(Instant.now(clock), latest)));
            Event output = prediction.getOutput();
            // The detector's decision score is not a probability. Keep the normalized UI value
            // categorical until there is a labelled calibration set.
            int score = output.getType() == Event.EventType.ANOMALOUS ? 100 : 0;
            int deviation = (int) Math.round((rarity(deviceId, deviceCounts, chronological.size())
                    + rarity(ipAddress, ipCounts, chronological.size())) / 2.0);
            return new PredictionResult(score, deviation, true, score >= threshold,
                    MODEL_VERSION, null, chronological.size(), Map.of(
                    "device", rarity(deviceId, deviceCounts, chronological.size()),
                    "network", rarity(ipAddress, ipCounts, chronological.size())));
        } catch (RuntimeException ex) {
            // Authentication remains available under deterministic rules if the optional model fails.
            return new PredictionResult(0, 0, false, false, MODEL_VERSION,
                    "model_unavailable", 0, Map.of());
        }
    }

    public ProfileSummary profile(String tenantId, String userId) {
        List<SecurityEvent> trusted = events
                .findTop100ByTenantIdAndUserIdAndEventTypeAndSeverityOrderByTimestampDesc(
                        tenantId, userId, EventType.LOGIN_SUCCESS, Severity.INFO)
                .stream().filter(BehavioralAnomalyModel::trustedLogin).limit(profileWindow).toList();
        List<SecurityEvent> chronological = new ArrayList<>(trusted);
        Collections.reverse(chronological);
        return new ProfileSummary(MODEL_VERSION, enabled, trusted.size(), minimumSamples,
                trusted.size() >= minimumSamples,
                counts(chronological, SecurityEvent::getDevice).size(),
                counts(chronological, SecurityEvent::getIp).size(),
                chronological.stream().filter(e -> e.getTimestamp() != null).map(SecurityEvent::getTimestamp).findFirst().orElse(null),
                chronological.stream().filter(e -> e.getTimestamp() != null).map(SecurityEvent::getTimestamp).reduce((a,b)->b).orElse(null));
    }

    private static ArrayExample<Event> example(Event.EventType type, double[] values) {
        return new ArrayExample<>(new Event(type), FEATURES, values);
    }

    private static double[] features(Instant at, Instant previous) {
        double hour = at == null ? 12 : at.atZone(ZoneOffset.UTC).getHour() + at.atZone(ZoneOffset.UTC).getMinute() / 60.0;
        double weekday = at == null ? 3 : at.atZone(ZoneOffset.UTC).getDayOfWeek().getValue() - 1;
        double gap = at == null || previous == null ? 0.5 : Math.min(1.0,
                Math.log1p(Math.max(0, Duration.between(previous, at).toHours())) / Math.log1p(720));
        return new double[]{Math.cos(2 * Math.PI * hour / 24), Math.sin(2 * Math.PI * hour / 24), gap,
                Math.cos(2 * Math.PI * weekday / 7), Math.sin(2 * Math.PI * weekday / 7)};
    }

    private static Map<String, Long> counts(List<SecurityEvent> events, Function<SecurityEvent, String> getter) {
        Map<String, Long> result = new HashMap<>();
        for (SecurityEvent event : events) {
            String value = normalize(getter.apply(event));
            if (value != null) result.merge(value, 1L, Long::sum);
        }
        return result;
    }

    private static int rarity(String value, Map<String, Long> counts, int total) {
        String normalized = normalize(value);
        if (normalized == null || total == 0) return 0;
        return (int) Math.round(100.0 * (1.0 - (double) counts.getOrDefault(normalized, 0L) / total));
    }

    private static Instant previousTimestamp(List<SecurityEvent> history, int index) {
        return index > 0 ? history.get(index - 1).getTimestamp() : null;
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean trustedLogin(SecurityEvent e) {
        return "Login succeeded.".equals(e.getDescription());
    }

    public record PredictionResult(int anomalyScore, int behavioralDeviationScore, boolean modelReady,
                                   boolean anomalous, String modelVersion, String status, int trainingSamples,
                                   Map<String, Integer> featureRarity) {
        static PredictionResult unavailable(String status) {
            return new PredictionResult(0, 0, false, false, MODEL_VERSION, status, 0, Map.of());
        }
    }

    public record ProfileSummary(String modelVersion, boolean enabled, int trainingSamples, int minimumSamples,
                                 boolean ready, int knownDevices, int knownNetworks,
                                 Instant firstTrustedLogin, Instant latestTrustedLogin) { }
}
