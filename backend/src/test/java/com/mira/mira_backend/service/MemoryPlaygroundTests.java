package com.mira.mira_backend.service;

import com.mira.mira_backend.ai.AICompletion;
import com.mira.mira_backend.ai.AIProvider;
import com.mira.mira_backend.ai.AIRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MemoryPlaygroundTests {
    private final StyleProfileService profiles = mock(StyleProfileService.class);
    private final AIProvider provider = mock(AIProvider.class);
    private final MemoryPlayground playground = new MemoryPlayground(profiles, provider);
    private final UUID userId = UUID.randomUUID();

    @Test
    void comparesTheSamePromptAndAddsMemoryOnlyToThePersonalizedRequest() {
        when(profiles.activeStylePrompt(userId)).thenReturn(Optional.of("Prefer concise answers."));
        when(provider.generate(any())).thenReturn(
                new AICompletion("Standard"), new AICompletion("Personalized"));

        assertEquals(new MemoryPlayground.Comparison("Standard", "Personalized"),
                playground.compare(userId, " How does compound interest work? "));

        ArgumentCaptor<AIRequest> calls = ArgumentCaptor.forClass(AIRequest.class);
        verify(provider, times(2)).generate(calls.capture());
        verify(profiles).activeStylePrompt(userId);
        List<AIRequest> requests = calls.getAllValues();
        assertEquals(2, requests.get(0).messages().size());
        assertEquals(3, requests.get(1).messages().size());
        assertEquals(requests.get(0).messages().getFirst(), requests.get(1).messages().getFirst());
        assertEquals(requests.get(0).messages().getLast(), requests.get(1).messages().getLast());
        assertEquals("Prefer concise answers.", requests.get(1).messages().get(1).content());
    }

    @Test
    void skipsProviderCallsWhenThereIsNoActiveStyle() {
        when(profiles.activeStylePrompt(userId)).thenReturn(Optional.empty());
        assertThrows(InvalidRequestException.class, () -> playground.compare(userId, "Explain this."));
        verifyNoInteractions(provider);
    }
}
