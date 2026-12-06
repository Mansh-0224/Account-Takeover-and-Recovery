package com.ato.containment.dto;

import com.ato.containment.model.RiskAssessment;

import java.time.Instant;
import java.util.List;

public record RiskAssessmentDto(
        String id,
        String userId,
        int score,
        int behavioralAnomalyScore,
        boolean behavioralModelReady,
        int ruleBasedScore,
        int behavioralDeviationScore,
        String riskCategory,
        String evidenceQuality,
        String modelVersion,
        String explanation,
        String recommendedAction,
        String riskLevel,
        List<String> signals,
        String triggerType,
        String decision,
        Instant createdAt) {

    public static RiskAssessmentDto from(RiskAssessment assessment) {
        return new RiskAssessmentDto(
                assessment.getId(),
                assessment.getUserId(),
                assessment.getScore(),
                assessment.getBehavioralAnomalyScore(),
                assessment.isBehavioralModelReady(),
                assessment.getRuleBasedScore(),
                assessment.getBehavioralDeviationScore(),
                assessment.getRiskCategory(),
                assessment.getEvidenceQuality(),
                assessment.getModelVersion(),
                assessment.getExplanation(),
                assessment.getRecommendedAction(),
                assessment.getRiskLevel().name(),
                assessment.getSignals(),
                assessment.getTriggerType().name(),
                assessment.getDecision().name(),
                assessment.getCreatedAt());
    }
}
