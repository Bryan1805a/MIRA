package com.mira.mira_backend.dto;

import com.mira.mira_backend.entity.AiResponse;
import com.mira.mira_backend.entity.AiResponseStatus;
import com.mira.mira_backend.entity.Message;
import com.mira.mira_backend.entity.MessageRole;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        MessageRole role,
        String content,
        Instant createdAt,
        ResponseMetadata response
) {
    public static MessageResponse assistant(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getRole(),
                message.getContent(),
                message.getCreatedAt(),
                null
        );
    }

    /**
     * Assistant messages carry the owning response so the client can offer
     * regeneration for any answer, including ones loaded from history.
     */
    public static MessageResponse assistant(
            Message message,
            AiResponse response,
            int attemptCount
    ) {
        ResponseMetadata metadata = response == null
                ? null
                : new ResponseMetadata(
                        response.getId(),
                        response.getStatus(),
                        attemptCount,
                        response.hasImageInput()
                );

        return new MessageResponse(
                message.getId(),
                message.getRole(),
                message.getContent(),
                message.getCreatedAt(),
                metadata
        );
    }

    public static MessageResponse user(
            Message message,
            AiResponse response,
            int attemptCount
    ) {
        ResponseMetadata metadata = response == null
                ? null
                : new ResponseMetadata(
                        response.getId(),
                        response.getStatus(),
                        attemptCount,
                        response.hasImageInput()
                );

        return new MessageResponse(
                message.getId(),
                message.getRole(),
                message.getContent(),
                message.getCreatedAt(),
                metadata
        );
    }

    public record ResponseMetadata(
            UUID id,
            AiResponseStatus status,
            int attemptCount,
            boolean imageInput
    ) {
    }
}
