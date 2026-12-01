package com.mira.mira_backend.ai;

import java.util.Objects;

public record AIMessage(
        AIRole role,
        String content,
        String imageDataUrl
) {
    public AIMessage(AIRole role, String content) {
        this(role, content, null);
    }

    public AIMessage {
        role = Objects.requireNonNull(role, "role must not be null");

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "content must not be blank"
            );
        }
    }
}
