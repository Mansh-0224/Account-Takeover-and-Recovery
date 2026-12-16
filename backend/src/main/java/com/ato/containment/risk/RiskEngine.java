package com.ato.containment.risk;

import com.ato.containment.model.*;
import com.ato.containment.repository.SessionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Explainable hybrid scorer. ML evidence can raise scrutiny, but cannot alone block or contain an account. */
@Component
public class RiskEngine {
    static final int MEDIUM_THRESHOLD = 30;
    static final int HIGH_THRESHOLD = 60;
    static final int FAILED_LOGIN_THRESHOLD = 3;
    static final Duration RECENT_PASSWORD_CHANGE_WINDOW = Duration.ofMinutes(10);
    static final int SUSPICIOUS_SESSION_COUNT_THRESHOLD = 3;

    private final SessionRepository sessions;
    private final BehavioralAnomalyModel model;
    private final double ruleWeight;
    private final double behaviorWeight;
    private final double mlWeight;
    private final boolean shadowMode;
    private final boolean mlAutoContainmentEnabled;

    @Autowired
    public RiskEngine(SessionRepository sessions, BehavioralAnomalyModel model,
                      @Value("${app.risk.weights.rule:0.70}") double ruleWeight,
                      @Value("${app.risk.weights.behavior:0.20}") double behaviorWeight,
                      @Value("${app.risk.weights.ml:0.10}") double mlWeight,
                      @Value("${app.risk.ml.shadow-mode:true}") boolean shadowMode,
                      @Value("${app.risk.ml.auto-containment-enabled:false}") boolean mlAutoContainmentEnabled) {
        if (ruleWeight < 0 || behaviorWeight < 0 || mlWeight < 0 || ruleWeight + behaviorWeight + mlWeight <= 0)
            throw new IllegalArgumentException("Risk weights must be non-negative and at least one must be positive.");
        double sum = ruleWeight + behaviorWeight + mlWeight;
        this.sessions = sessions;
        this.model = model;
        this.ruleWeight = ruleWeight / sum;
        this.behaviorWeight = behaviorWeight / sum;
        this.mlWeight = mlWeight / sum;
        this.shadowMode = shadowMode;
        this.mlAutoContainmentEnabled = mlAutoContainmentEnabled;
    }

    public RiskEngine(SessionRepository sessions, BehavioralAnomalyModel model) {
        this(sessions, model, 0.70, 0.20, 0.10, true, false);
    }

    public RiskEngine(SessionRepository sessions, BehavioralAnomalyModel model, double ruleWeight,
                      double behaviorWeight, double mlWeight) {
        this(sessions, model, ruleWeight, behaviorWeight, mlWeight, true, false);
    }

    public record Result(int score, RiskLevel level, Set<RiskSignal> signals, RiskDecision decision,
                         int behavioralAnomalyScore, boolean behavioralModelReady, int ruleBasedScore,
                         int behavioralDeviationScore, String riskCategory, String evidenceQuality,
                         String modelVersion, String explanation, String recommendedAction,
                         List<String> triggeredFactors) {
        public Result(int score, RiskLevel level, Set<RiskSignal> signals, RiskDecision decision) {
            this(score, level, signals, decision, 0, false, score, 0,
                    category(score), "LOW", BehavioralAnomalyModel.MODEL_VERSION,
                    "Risk assessment based on deterministic rules; the behavioral model is not ready.",
                    action(decision), descriptions(signals));
        }
    }

    public Result assessLogin(User user, String deviceId, String ipAddress, String ignoredClientLocation) {
        Set<RiskSignal> signals = new LinkedHashSet<>();
        if (deviceId != null && !deviceId.isBlank() && !sessions.existsByUserIdAndDeviceId(user.getId(), deviceId))
            signals.add(RiskSignal.NEW_DEVICE);
        // Client-supplied X-Simulated-Location is intentionally not trusted as geographic evidence.
        if (user.getFailedLoginCount() >= FAILED_LOGIN_THRESHOLD) signals.add(RiskSignal.MULTIPLE_FAILED_LOGINS);
        if (user.getPasswordChangedAt() != null) {
            Duration age = Duration.between(user.getPasswordChangedAt(), Instant.now());
            if (!age.isNegative() && age.compareTo(RECENT_PASSWORD_CHANGE_WINDOW) <= 0)
                signals.add(RiskSignal.PASSWORD_CHANGED);
        }
        if (sessions.countByUserIdAndStatus(user.getId(), SessionStatus.ACTIVE) >= SUSPICIOUS_SESSION_COUNT_THRESHOLD)
            signals.add(RiskSignal.SUSPICIOUS_SESSION);

        BehavioralAnomalyModel.PredictionResult prediction = model.predict(
                user.getTenant().getId(), user.getId(), deviceId, ipAddress);
        if (prediction.anomalous()) signals.add(RiskSignal.BEHAVIORAL_ANOMALY);
        int rules = signals.stream().filter(s -> s != RiskSignal.BEHAVIORAL_ANOMALY)
                .mapToInt(RiskSignal::getPoints).sum();
        // In shadow mode the model is observed and logged, but has no influence
        // on the score or policy until a validated evaluation supports promotion.
        int mlScoreForDecision = shadowMode ? 0 : prediction.anomalyScore();
        int weighted = weightedScore(rules, prediction.behavioralDeviationScore(), mlScoreForDecision);
        // Preserve the established deterministic high-risk policy. The model cannot promote a login to containment.
        if (rules >= HIGH_THRESHOLD) weighted = Math.max(weighted, HIGH_THRESHOLD);
        boolean block = rules >= HIGH_THRESHOLD || (!shadowMode && mlAutoContainmentEnabled
                && rules >= 40 && prediction.anomalous());
        return result(weighted, signals, rules, prediction, block);
    }

    public Result assessTokenReplay() {
        Set<RiskSignal> signals = Set.of(RiskSignal.TOKEN_REPLAY);
        return result(50, signals, 50, BehavioralAnomalyModel.PredictionResult.unavailable("not_applicable"), true);
    }

    private int weightedScore(int rules, int behavior, int ml) {
        double value = Math.min(100, rules) * ruleWeight + behavior * behaviorWeight + ml * mlWeight;
        return Math.max(0, Math.min(100, (int) Math.round(value)));
    }

    private Result result(int score, Set<RiskSignal> signals, int rules,
                           BehavioralAnomalyModel.PredictionResult p, boolean deterministicBlock) {
        RiskLevel level = classify(score);
        RiskDecision decision = deterministicBlock ? RiskDecision.BLOCK
                : level != RiskLevel.LOW && (!shadowMode || rules >= MEDIUM_THRESHOLD)
                ? RiskDecision.CHALLENGE : RiskDecision.ALLOW;
        String evidence = !p.modelReady() ? "LOW" : p.trainingSamples() >= 50 ? "HIGH" : "MODERATE";
        List<String> factors = new ArrayList<>();
        int ruleContribution = weightedContribution(Math.min(100, rules), ruleWeight);
        int behaviorContribution = weightedContribution(p.behavioralDeviationScore(), behaviorWeight);
        int modelContribution = weightedContribution(shadowMode ? 0 : p.anomalyScore(), mlWeight);
        factors.add(String.format(Locale.ROOT,
                "Deterministic rule subtotal: %d/100 (about +%d final-score points; source: authentication and session checks).",
                Math.min(100, rules), ruleContribution));
        if (p.featureRarity().containsKey("device")) {
            factors.add(String.format(Locale.ROOT,
                    "Device familiarity deviation: %d/100; network familiarity deviation: %d/100 (about +%d final-score points together; source: frequencies in %d clean successful logins).",
                    p.featureRarity().get("device"), p.featureRarity().get("network"),
                    behaviorContribution, p.trainingSamples()));
        }
        if (p.modelReady()) {
            factors.add(String.format(Locale.ROOT,
                    "Temporal one-class SVM output: %d/100 (about +%d final-score points%s; source: UTC login hour, weekday, and interval patterns in %d clean successful logins; this is an anomaly score, not an attack probability).",
                    p.anomalyScore(), modelContribution, shadowMode ? "; excluded while shadow mode is active" : "", p.trainingSamples()));
        } else {
            factors.add("Temporal one-class SVM output is unavailable; deterministic rules remain active and no model contribution was applied.");
        }
        for (RiskSignal signal : signals) {
            if (signal == RiskSignal.BEHAVIORAL_ANOMALY)
                factors.add("A temporal behavioral anomaly was detected; it is advisory and is not an attack probability.");
            else {
                double ruleScale = rules <= 100 || rules == 0 ? 1.0 : 100.0 / rules;
                int contribution = weightedContribution((int) Math.round(signal.getPoints() * ruleScale), ruleWeight);
                factors.add(String.format(Locale.ROOT, "%s (rule value %d; about +%d final-score points; evidence: %s).",
                        signal.getDescription(), signal.getPoints(), contribution, signalSource(signal)));
            }
        }
        String explanation = factors.isEmpty()
                ? "No configured risk signals were triggered. The score reflects the available login evidence."
                : String.join(" ", factors);
        return new Result(score, level, Set.copyOf(signals), decision, p.anomalyScore(), p.modelReady(),
                Math.min(100, rules), p.behavioralDeviationScore(), category(score), evidence, p.modelVersion(), explanation,
                action(decision), List.copyOf(factors));
    }

    static String category(int score) {
        if (score < 20) return "LEGITIMATE";
        if (score < 40) return "SUSPICIOUS";
        if (score < 70) return "HIGH_RISK";
        return "LIKELY_ACCOUNT_TAKEOVER";
    }

    private static String action(RiskDecision decision) {
        return switch (decision) {
            case ALLOW -> "Allow login and record the assessment.";
            case CHALLENGE -> "Allow login under the current policy and monitor; step-up verification is not implemented.";
            case BLOCK -> "Block login and invoke the deterministic containment workflow.";
        };
    }

    private static int weightedContribution(int componentScore, double weight) {
        return (int) Math.round(Math.max(0, Math.min(100, componentScore)) * weight);
    }

    private static String signalSource(RiskSignal signal) {
        return switch (signal) {
            case NEW_DEVICE -> "current device identifier compared with this account's tenant-scoped session history";
            case MULTIPLE_FAILED_LOGINS -> "failed-login counter for this account";
            case PASSWORD_CHANGED -> "account password-change timestamp";
            case SUSPICIOUS_SESSION -> "active-session count for this account";
            case TOKEN_REPLAY -> "server-side session token replay detector";
            case BEHAVIORAL_ANOMALY -> "tenant-scoped local temporal model";
            case UNUSUAL_LOCATION -> "legacy stored signal; no longer generated";
        };
    }

    private static List<String> descriptions(Set<RiskSignal> signals) {
        return signals.stream().map(RiskSignal::getDescription).toList();
    }

    static RiskLevel classify(int score) {
        if (score >= HIGH_THRESHOLD) return RiskLevel.HIGH;
        if (score >= MEDIUM_THRESHOLD) return RiskLevel.MEDIUM;
        return RiskLevel.LOW;
    }
}
