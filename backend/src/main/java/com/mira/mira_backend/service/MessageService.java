package com.mira.mira_backend.service;

import com.mira.mira_backend.ai.AICompletion;
import com.mira.mira_backend.ai.AIErrorCategory;
import com.mira.mira_backend.ai.AIMessage;
import com.mira.mira_backend.ai.AIProvider;
import com.mira.mira_backend.ai.AIProviderException;
import com.mira.mira_backend.ai.AIRequest;
import com.mira.mira_backend.ai.AIRole;

import com.mira.mira_backend.dto.AssistantResponseResponse;
import com.mira.mira_backend.dto.MessagePageResponse;
import com.mira.mira_backend.dto.MessageResponse;
import com.mira.mira_backend.dto.SendMessageResponse;

import com.mira.mira_backend.metrics.MiraMetrics;

import com.mira.mira_backend.entity.AiResponse;
import com.mira.mira_backend.entity.AttemptOutcome;
import com.mira.mira_backend.entity.Message;
import com.mira.mira_backend.entity.MessageRole;
import com.mira.mira_backend.entity.AiProcessingAttempt;

import com.mira.mira_backend.repository.AiProcessingAttemptRepository;
import com.mira.mira_backend.repository.AiResponseRepository;
import com.mira.mira_backend.repository.ConversationRepository;
import com.mira.mira_backend.repository.MessageRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class MessageService {

    private static final int MAX_CONTEXT_MESSAGES = 10;
    private static final int MAX_MESSAGE_LIMIT = 100;

    static final String SYSTEM_PROMPT = """
            You are MIRA, a helpful conversational assistant.
            Follow the user's current instructions over any prior preference.
            Be accurate, clear, and concise.
            The client renders light Markdown: use "## " headings to separate
            sections when an answer has more than one, "**bold**" for key terms,
            "- " for bullet lists, and fenced code blocks with a language tag for
            code. Keep paragraphs short. Do not use LaTeX, KaTeX, tables, or
            dollar-delimited math; write formulas as plain text instead.
            """;

    private final MessageTransactionService transactionService;
    private final MessageRepository messageRepository;
    private final AiResponseRepository aiResponseRepository;
    private final AiProcessingAttemptRepository attemptRepository;
    private final ConversationRepository conversationRepository;
    private final AIProvider aiProvider;
    private final StyleProfileService styleProfileService;
    private final MemoryExtractionService memoryExtractionService;
    private final MiraMetrics metrics;

    public MessageService(
            MessageTransactionService transactionService,
            MessageRepository messageRepository,
            AiResponseRepository aiResponseRepository,
            AiProcessingAttemptRepository attemptRepository,
            ConversationRepository conversationRepository,
            AIProvider aiProvider,
            StyleProfileService styleProfileService,
            MemoryExtractionService memoryExtractionService,
            MiraMetrics metrics
    ) {
        this.transactionService = transactionService;
        this.messageRepository = messageRepository;
        this.aiResponseRepository = aiResponseRepository;
        this.attemptRepository = attemptRepository;
        this.conversationRepository = conversationRepository;
        this.aiProvider = aiProvider;
        this.styleProfileService = styleProfileService;
        this.memoryExtractionService = memoryExtractionService;
        this.metrics = metrics;
    }

    public SendMessageResponse send(
            UUID userId,
            UUID conversationId,
            String content,
            String idempotencyKey
    ) {
        return send(userId, conversationId, content, idempotencyKey, null);
    }

    public SendMessageResponse sendImage(
            UUID userId,
            UUID conversationId,
            String content,
            String idempotencyKey,
            byte[] image
    ) {
        if (content.isBlank() || content.length() > 4000) {
            throw new InvalidRequestException("Enter a question of up to 4000 characters.");
        }
        return send(userId, conversationId, content, idempotencyKey, VisionImage.dataUrl(image));
    }

    private SendMessageResponse send(
            UUID userId,
            UUID conversationId,
            String content,
            String idempotencyKey,
            String imageDataUrl
    ) {
        validateIdempotencyKey(idempotencyKey);

        String normalizedContent = content.trim();

        String requestBody = conversationId + "|" + normalizedContent;
        boolean imageInput = imageDataUrl != null;
        if (imageInput) {
            requestBody += "|" + RequestHash.sha256(imageDataUrl);
        }
        String requestHash = RequestHash.sha256(requestBody);

        Optional<AiResponse> existing = aiResponseRepository
                .findByUserIdAndOperationAndIdempotencyKey(
                        userId,
                        MessageTransactionService.SEND_OPERATION,
                        idempotencyKey
                );

        if (existing.isPresent()) {
            return replay(
                    existing.get(),
                    userId,
                    conversationId,
                    requestHash,
                    imageInput
            );
        }

        MessageTransactionService.PendingMessage pending;

        try {
            pending = transactionService.beginSend(
                    userId,
                    conversationId,
                    normalizedContent,
                    idempotencyKey,
                    requestHash,
                    imageInput
            );
        } catch (DataIntegrityViolationException exception) {
            AiResponse concurrent = aiResponseRepository
                    .findByUserIdAndOperationAndIdempotencyKey(
                            userId,
                            MessageTransactionService.SEND_OPERATION,
                            idempotencyKey
                    )
                    .orElseThrow(() -> exception);

            return replay(
                    concurrent,
                    userId,
                    conversationId,
                    requestHash,
                    imageInput
            );
        }

        return generateAndFinish(
                pending,
                userId,
                conversationId,
                imageDataUrl
        );
    }

    public SendMessageResponse retry(
        UUID userId,
        UUID conversationId,
        UUID responseId,
        String idempotencyKey
    ) {
        validateIdempotencyKey(idempotencyKey);
    
        aiResponseRepository
                .findByIdAndUserIdAndConversationId(
                        responseId,
                        userId,
                        conversationId
                )
                .orElseThrow(ConversationNotFoundException::new);
    
        Optional<AiProcessingAttempt> existingAttempt =
                attemptRepository.findByResponseIdAndIdempotencyKey(
                        responseId,
                        idempotencyKey
                );
    
        if (existingAttempt.isPresent()) {
            return transactionService.currentResult(
                    responseId,
                    userId,
                    conversationId
            );
        }
    
        MessageTransactionService.PendingMessage pending;
    
        try {
            pending = transactionService.beginRetry(
                    userId,
                    conversationId,
                    responseId,
                    idempotencyKey
            );
        } catch (DataIntegrityViolationException
                 | InvalidRequestException exception) {
            /*
             * A concurrent retry may have committed the same idempotency key
             * after our lookup. If it did, return the existing result.
             * Otherwise the original failure is real.
             */
            if (attemptRepository
                    .findByResponseIdAndIdempotencyKey(
                            responseId,
                            idempotencyKey
                    )
                    .isPresent()) {
                return transactionService.currentResult(
                        responseId,
                        userId,
                        conversationId
                );
            }
    
            throw exception;
        }
    
        metrics.chatRetry();

        return generateAndFinish(
                pending,
                userId,
                conversationId,
                null
        );
    }

    public record RegenerateResult(
            AssistantResponseResponse assistantResponse,
            boolean regenerated
    ) {
    }

    /**
     * Replaces the answer for a completed response. The previous text stays
     * visible until the replacement is ready, and survives a provider failure.
     */
    public RegenerateResult regenerate(
            UUID userId,
            UUID conversationId,
            UUID responseId,
            String idempotencyKey
    ) {
        validateIdempotencyKey(idempotencyKey);

        AiResponse existing = aiResponseRepository
                .findByIdAndUserIdAndConversationId(
                        responseId,
                        userId,
                        conversationId
                )
                .orElseThrow(ConversationNotFoundException::new);

        Optional<AiProcessingAttempt> existingAttempt =
                attemptRepository.findByResponseIdAndIdempotencyKey(
                        responseId,
                        idempotencyKey
                );

        if (existingAttempt.isPresent()) {
            return replayRegenerate(
                    existing,
                    existingAttempt.get(),
                    userId,
                    conversationId
            );
        }

        MessageTransactionService.PendingMessage pending;

        try {
            pending = transactionService.beginRegenerate(
                    userId,
                    conversationId,
                    responseId,
                    idempotencyKey
            );
        } catch (DataIntegrityViolationException
                 | InvalidRequestException exception) {
            Optional<AiProcessingAttempt> raced =
                    attemptRepository
                            .findByResponseIdAndIdempotencyKey(
                                    responseId,
                                    idempotencyKey
                            );

            if (raced.isPresent()) {
                return replayRegenerate(
                        existing,
                        raced.get(),
                        userId,
                        conversationId
                );
            }

            throw exception;
        }

        AIRequest request = buildRequest(
                userId,
                conversationId,
                existing.getAssistantMessage() == null
                        ? null
                        : existing.getAssistantMessage().getId()
        );

        try {
            AICompletion completion = aiProvider.generate(request);

            SendMessageResponse result =
                    transactionService.completeRegenerate(
                            pending,
                            userId,
                            conversationId,
                            completion.content()
                    );

            metrics.chatRegenerate();

            return new RegenerateResult(
                    result.assistantResponse(),
                    true
            );
        } catch (AIProviderException exception) {
            metrics.chatProviderError(
                    exception.category().name()
            );
            metrics.chatRegenerate();

            SendMessageResponse unchanged =
                    transactionService.failRegenerate(
                            pending,
                            userId,
                            conversationId,
                            exception.category().name(),
                            exception.category()
                                    == AIErrorCategory.TIMEOUT
                    );

            return new RegenerateResult(
                    unchanged.assistantResponse(),
                    false
            );
        } catch (RuntimeException exception) {
            SendMessageResponse unchanged =
                    transactionService.failRegenerate(
                            pending,
                            userId,
                            conversationId,
                            "UNEXPECTED",
                            false
                    );

            return new RegenerateResult(
                    unchanged.assistantResponse(),
                    false
            );
        }
    }

    private RegenerateResult replayRegenerate(
            AiResponse existing,
            AiProcessingAttempt attempt,
            UUID userId,
            UUID conversationId
    ) {
        SendMessageResponse result = transactionService.currentResult(
                existing.getId(),
                userId,
                conversationId
        );

        return new RegenerateResult(
                result.assistantResponse(),
                attempt.getOutcome() == AttemptOutcome.SUCCESS
        );
    }

    @Transactional(readOnly = true)
    public MessagePageResponse listMessages(
            UUID userId,
            UUID conversationId,
            int limit,
            String cursor
    ) {
        if (limit < 1 || limit > MAX_MESSAGE_LIMIT) {
            throw new InvalidRequestException(
                    "limit must be between 1 and "
                            + MAX_MESSAGE_LIMIT + "."
            );
        }

        conversationRepository
                .findOwnedById(conversationId, userId)
                .orElseThrow(ConversationNotFoundException::new);

        int querySize = limit + 1;
        List<Message> rows;

        if (cursor == null || cursor.isBlank()) {
            rows = messageRepository.findFirstPage(
                    conversationId,
                    userId,
                    PageRequest.of(0, querySize)
            );
        } else {
            MessageCursor.Cursor decoded =
                    MessageCursor.decode(cursor);

            rows = messageRepository.findPageAfter(
                    conversationId,
                    userId,
                    decoded.createdAt(),
                    decoded.id(),
                    PageRequest.of(0, querySize)
            );
        }

        boolean hasMore = rows.size() > limit;

        List<Message> pageRows = hasMore
                ? rows.subList(0, limit)
                : rows;

        String nextCursor = null;

        if (hasMore) {
            Message last = pageRows.get(pageRows.size() - 1);

            nextCursor = MessageCursor.encode(
                    last.getCreatedAt(),
                    last.getId()
            );
        }

        return new MessagePageResponse(
                pageRows.stream()
                        .map(this::toMessageResponse)
                        .toList(),
                nextCursor
        );
    }

    private SendMessageResponse replay(
            AiResponse existing,
            UUID userId,
            UUID conversationId,
            String requestHash,
            boolean imageInput
    ) {
        if (existing.hasImageInput() != imageInput
                || !existing.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException();
        }

        return transactionService.currentResult(
                existing.getId(),
                userId,
                conversationId
        );
    }

    private SendMessageResponse generateAndFinish(
            MessageTransactionService.PendingMessage pending,
            UUID userId,
            UUID conversationId,
            String imageDataUrl
    ) {
        AIRequest request;
        if (imageDataUrl == null) {
            request = buildRequest(userId, conversationId, null);
        } else {
            List<AIMessage> messages = systemMessages(userId);
            messages.add(new AIMessage(AIRole.USER, pending.userMessage().content(), imageDataUrl));
            request = new AIRequest(messages);
        }
        AICompletion completion;

        try {
            completion = aiProvider.generate(request);
        } catch (AIProviderException exception) {
            metrics.chatProviderError(exception.category().name());

            if (exception.category() == AIErrorCategory.TIMEOUT) {
                metrics.chatOutcome("unknown");
                return transactionService.unknown(
                        pending,
                        userId,
                        conversationId,
                        exception.category().name()
                );
            }

            metrics.chatOutcome("failed");
            return transactionService.fail(
                    pending,
                    userId,
                    conversationId,
                    exception.category().name()
            );
        } catch (RuntimeException exception) {
            metrics.chatOutcome("unknown");
            return transactionService.unknown(
                    pending,
                    userId,
                    conversationId,
                    "UNEXPECTED"
            );
        }

        SendMessageResponse response = transactionService.complete(
            pending,
            userId,
            conversationId,
            completion.content()
        );

        metrics.chatOutcome("completed");

        if (imageDataUrl != null) {
            return response;
        }

        try {
            memoryExtractionService.scheduleAfterCompletion(
                    userId,
                    conversationId,
                    response.assistantResponse().id()
            );
        } catch (RuntimeException exception) {
            /*
             * Memory extraction is advisory. Scheduling failure must not
             * turn a successful chat response into an error.
             */
        }

        return response;
    }

    /**
     * @param excludedMessageId message to leave out of the context, used when
     *                          regenerating so the model does not simply echo
     *                          the answer it is replacing
     */
    private AIRequest buildRequest(
            UUID userId,
            UUID conversationId,
            UUID excludedMessageId
    ) {
        List<Message> recent = messageRepository.findRecent(
                conversationId,
                userId,
                PageRequest.of(0, MAX_CONTEXT_MESSAGES)
        );

        List<Message> chronological = new ArrayList<>(recent);
        Collections.reverse(chronological);

        List<AIMessage> messages = systemMessages(userId);

        for (Message message : chronological) {
            if (excludedMessageId != null
                    && excludedMessageId.equals(message.getId())) {
                continue;
            }

            AIRole role = message.getRole() == MessageRole.USER
                    ? AIRole.USER
                    : AIRole.ASSISTANT;

            messages.add(new AIMessage(role, message.getContent()));
        }

        return new AIRequest(messages);
    }

    private List<AIMessage> systemMessages(UUID userId) {
        List<AIMessage> messages = new ArrayList<>();
        messages.add(new AIMessage(AIRole.SYSTEM, SYSTEM_PROMPT));

        try {
            styleProfileService.activeStylePrompt(userId)
                    .ifPresent(stylePrompt -> messages.add(
                            new AIMessage(AIRole.SYSTEM, stylePrompt)
                    ));
        } catch (RuntimeException exception) {
            /*
             * Memory is advisory. A profile lookup failure must never
             * block the user's chat request.
             */
        }

        return messages;
    }

    private MessageResponse toMessageResponse(Message message) {
        if (message.getRole() == MessageRole.ASSISTANT) {
            AiResponse owningResponse = aiResponseRepository
                    .findByAssistantMessageId(message.getId())
                    .orElse(null);

            if (owningResponse == null) {
                return MessageResponse.assistant(message);
            }

            int attemptCount = (int) attemptRepository
                    .countByResponseId(owningResponse.getId());

            return MessageResponse.assistant(
                    message,
                    owningResponse,
                    attemptCount
            );
        }

        AiResponse response = aiResponseRepository
                .findByUserMessageId(message.getId())
                .orElse(null);

        if (response == null) {
            return MessageResponse.user(message, null, 0);
        }

        int attemptCount = (int) attemptRepository
                .countByResponseId(response.getId());

        return MessageResponse.user(
                message,
                response,
                attemptCount
        );
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 128) {
            throw new InvalidRequestException(
                    "Idempotency-Key must be between 1 and 128 characters."
            );
        }
    }
}
