package com.mira.mira_backend.controller;

import com.mira.mira_backend.service.MemoryPlayground;
import com.mira.mira_backend.service.MemoryTimeline;
import com.mira.mira_backend.service.MessageRateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/memory")
public class MemoryWorkspaceController {
    public record TestPrompt(@NotBlank @Size(max = 4000) String prompt) {
    }

    private final MemoryPlayground playground;
    private final MemoryTimeline timeline;
    private final MessageRateLimiter rateLimiter;

    public MemoryWorkspaceController(MemoryPlayground playground, MemoryTimeline timeline,
                                     MessageRateLimiter rateLimiter) {
        this.playground = playground;
        this.timeline = timeline;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/playground")
    public MemoryPlayground.Comparison compare(@AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody TestPrompt request) {
        UUID userId = UUID.fromString(jwt.getSubject());
        rateLimiter.check(userId, 2);
        return playground.compare(userId, request.prompt());
    }

    @GetMapping("/timeline")
    public List<MemoryTimeline.Event> timeline(@AuthenticationPrincipal Jwt jwt) {
        return timeline.recent(UUID.fromString(jwt.getSubject()));
    }
}
