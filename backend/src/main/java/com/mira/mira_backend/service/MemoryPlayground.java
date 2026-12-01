package com.mira.mira_backend.service;

import com.mira.mira_backend.ai.AIMessage;
import com.mira.mira_backend.ai.AIProvider;
import com.mira.mira_backend.ai.AIRequest;
import com.mira.mira_backend.ai.AIRole;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class MemoryPlayground {
    public record Comparison(String standard, String personalized) {
    }

    private final StyleProfileService profiles;
    private final AIProvider provider;

    public MemoryPlayground(StyleProfileService profiles, AIProvider provider) {
        this.profiles = profiles;
        this.provider = provider;
    }

    public Comparison compare(UUID userId, String prompt) {
        String profile = profiles.activeStylePrompt(userId)
                .orElseThrow(() -> new InvalidRequestException(
                        "Turn on memory and save at least one style preference before comparing."));
        AIMessage system = new AIMessage(AIRole.SYSTEM, MessageService.SYSTEM_PROMPT);
        AIMessage question = new AIMessage(AIRole.USER, prompt.trim());
        String standard = provider.generate(new AIRequest(List.of(system, question))).content();
        String personalized = provider.generate(new AIRequest(List.of(
                system, new AIMessage(AIRole.SYSTEM, profile), question))).content();
        return new Comparison(standard, personalized);
    }
}
