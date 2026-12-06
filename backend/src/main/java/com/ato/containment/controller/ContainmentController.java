package com.ato.containment.controller;

import com.ato.containment.dto.IncidentDto;
import com.ato.containment.incident.ContainmentService;
import com.ato.containment.security.AuthenticatedUser;
import com.ato.containment.security.CurrentSessionResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/containment/users")
public class ContainmentController {

    private final ContainmentService containmentService;
    private final CurrentSessionResolver currentSessionResolver;

    public ContainmentController(ContainmentService containmentService,
                                 CurrentSessionResolver currentSessionResolver) {
        this.containmentService = containmentService;
        this.currentSessionResolver = currentSessionResolver;
    }

    @PostMapping("/{userId}")
    public IncidentDto contain(@PathVariable String userId, HttpServletRequest request) {
        AuthenticatedUser actor = currentSessionResolver.require(request);
        return IncidentDto.from(containmentService.containManually(
                actor, userId, request.getRemoteAddr(), request.getHeader("X-Device-Id")));
    }
}
