package com.ato.containment.controller;

import com.ato.containment.dto.RiskAssessmentDto;
import com.ato.containment.exception.ForbiddenException;
import com.ato.containment.exception.ResourceNotFoundException;
import com.ato.containment.repository.RiskAssessmentRepository;
import com.ato.containment.security.AuthenticatedUser;
import com.ato.containment.security.CurrentSessionResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only history of risk assessments, always scoped to the caller's own
 * tenant (from {@link CurrentSessionResolver}, never a request parameter).
 */
@RestController
@RequestMapping("/api/risk-assessments")
public class RiskAssessmentController {

    private final RiskAssessmentRepository riskAssessmentRepository;
    private final CurrentSessionResolver currentSessionResolver;

    public RiskAssessmentController(RiskAssessmentRepository riskAssessmentRepository, CurrentSessionResolver currentSessionResolver) {
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.currentSessionResolver = currentSessionResolver;
    }

    @GetMapping
    public List<RiskAssessmentDto> list(HttpServletRequest request, @RequestParam(required = false) String userId) {
        AuthenticatedUser current = currentSessionResolver.require(request);
        boolean admin = isAdmin(current);
        if (userId != null && !admin && !userId.equals(current.userId()))
            throw new ResourceNotFoundException("No risk assessments found for this account.");
        List<com.ato.containment.model.RiskAssessment> results = admin && userId == null
                ? riskAssessmentRepository.findByTenantIdOrderByCreatedAtDesc(current.tenantId())
                : riskAssessmentRepository.findByTenantIdAndUserIdOrderByCreatedAtDesc(current.tenantId(),
                        userId == null ? current.userId() : userId);
        return results.stream().map(RiskAssessmentDto::from).toList();
    }

    @GetMapping("/{id}")
    public RiskAssessmentDto detail(HttpServletRequest request, @org.springframework.web.bind.annotation.PathVariable String id) {
        AuthenticatedUser current = currentSessionResolver.require(request);
        com.ato.containment.model.RiskAssessment assessment = riskAssessmentRepository
                .findByIdAndTenantId(id, current.tenantId())
                .filter(a -> isAdmin(current) || a.getUserId().equals(current.userId()))
                .orElseThrow(() -> new ResourceNotFoundException("No risk assessment found with this id."));
        return RiskAssessmentDto.from(assessment);
    }

    private static boolean isAdmin(AuthenticatedUser user) {
        return "TENANT_ADMIN".equals(user.role()) || "SECURITY_ADMIN".equals(user.role());
    }
}
