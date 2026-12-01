package com.mira.mira_backend.ai;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local-demo & !test")
class LocalDemoAIProvider implements AIProvider {
    @Override
    public AICompletion generate(AIRequest request) {
        if (request.jsonResponse()) {
            return new AICompletion("{\"candidates\":[]}");
        }

        if (request.messages().stream().anyMatch(message -> message.imageDataUrl() != null)) {
            return new AICompletion("Photo received. Enable DeepSeek to analyze photos.");
        }

        return new AICompletion(
                "This is a demo reply from your local MIRA backend. "
                        + "Connect an AI provider to generate answers."
        );
    }
}
