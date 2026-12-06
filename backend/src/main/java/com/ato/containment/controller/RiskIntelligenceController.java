package com.ato.containment.controller;

import com.ato.containment.exception.ForbiddenException;
import com.ato.containment.exception.ResourceNotFoundException;
import com.ato.containment.risk.BehavioralAnomalyModel;
import com.ato.containment.security.AuthenticatedUser;
import com.ato.containment.security.CurrentSessionResolver;
import com.ato.containment.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/risk-intelligence")
public class RiskIntelligenceController {
    private final CurrentSessionResolver sessions;
    private final UserRepository users;
    private final BehavioralAnomalyModel model;
    private final boolean mlEnabled;
    private final int minimumSamples;
    private final int anomalyThreshold;

    public RiskIntelligenceController(CurrentSessionResolver sessions, UserRepository users,
                                      BehavioralAnomalyModel model,
                                      @Value("${app.risk.ml.enabled:true}") boolean mlEnabled,
                                      @Value("${app.risk.ml.minimum-training-samples:20}") int minimumSamples,
                                      @Value("${app.risk.ml.anomaly-score-threshold:75}") int anomalyThreshold) {
        this.sessions = sessions; this.users = users; this.model = model;
        this.mlEnabled = mlEnabled; this.minimumSamples = minimumSamples; this.anomalyThreshold = anomalyThreshold;
    }

    @GetMapping("/model-health")
    public ModelHealth health(HttpServletRequest request) {
        requireAdmin(sessions.require(request));
        return new ModelHealth(mlEnabled, BehavioralAnomalyModel.MODEL_VERSION,
                "Tribuo one-class SVM", minimumSamples, anomalyThreshold,
                "Advisory anomaly scoring; not calibrated as attack probability.");
    }

    @GetMapping("/users/{userId}/profile")
    public BehavioralAnomalyModel.ProfileSummary profile(HttpServletRequest request, @PathVariable String userId) {
        AuthenticatedUser current = sessions.require(request);
        requireAdmin(current);
        if (users.findByIdAndTenantId(userId, current.tenantId()).isEmpty())
            throw new ResourceNotFoundException("No user found with this id.");
        return model.profile(current.tenantId(), userId);
    }

    private static void requireAdmin(AuthenticatedUser user) {
        if (!"TENANT_ADMIN".equals(user.role()) && !"SECURITY_ADMIN".equals(user.role()))
            throw new ForbiddenException("Administrator access is required for risk intelligence details.");
    }

    public record ModelHealth(boolean enabled, String modelVersion, String algorithm,
                              int minimumTrainingSamples, int anomalyThresholdScore, String limitation) { }
}
