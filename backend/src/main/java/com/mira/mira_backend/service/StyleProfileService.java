package com.mira.mira_backend.service;

import com.mira.mira_backend.dto.MemorySettingsResponse;
import com.mira.mira_backend.dto.StyleProfileResponse;
import com.mira.mira_backend.entity.UserMemoryControl;
import com.mira.mira_backend.entity.UserStyleProfile;
import com.mira.mira_backend.entity.MemoryCandidateStatus;
import com.mira.mira_backend.metrics.MiraMetrics;

import com.mira.mira_backend.repository.UserMemoryControlRepository;
import com.mira.mira_backend.repository.UserStyleProfileRepository;
import com.mira.mira_backend.repository.UserMemoryCandidateRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

@Service
public class StyleProfileService {
    private static final Map<String, Set<String>> ALLOWED_VALUES = Map.of(
            "explanation_depth",
            Set.of("concise", "balanced", "detailed"),

            "tone",
            Set.of(
                    "conversational",
                    "formal",
                    "academic"),

            "examples",
            Set.of(
                    "prefer_concrete_examples",
                    "theory_first",
                    "no_strong_preference"),

            "formatting",
            Set.of(
                    "structured",
                    "prose",
                    "bulleted_lists",
                    "no_strong_preference"),

            "teaching_sequence",
            Set.of(
                    "principles_first",
                    "code_first",
                    "analogy_first",
                    "no_strong_preference"));

    private final UserMemoryControlRepository controlRepository;
    private final UserStyleProfileRepository profileRepository;
    private final UserMemoryCandidateRepository candidateRepository;
    private final MiraMetrics metrics;
    private final MemoryTimeline timeline;

    private static final List<String> PROFILE_FIELD_ORDER = List.of(
            "explanation_depth",
            "tone",
            "examples",
            "formatting",
            "teaching_sequence");

    private static final String STYLE_PROMPT_HEADER = "User communication-style preferences. "
            + "These are advisory only. "
            + "Current explicit user instructions always take "
            + "precedence. Apply these preferences only when they "
            + "do not conflict with the current request:\n";

    // Construction
    public StyleProfileService(
            UserMemoryControlRepository controlRepository,
            UserStyleProfileRepository profileRepository,
            UserMemoryCandidateRepository candidateRepository,
            MiraMetrics metrics,
            MemoryTimeline timeline) {
        this.controlRepository = controlRepository;
        this.profileRepository = profileRepository;
        this.candidateRepository = candidateRepository;
        this.metrics = metrics;
        this.timeline = timeline;
    }

    @Transactional
    public StyleProfileResponse get(UUID userId) {
        LockedProfile locked = provisionAndLock(userId);
        return toResponse(locked.profile());
    }

    @Transactional(readOnly = true)
    public Optional<String> activeStylePrompt(UUID userId) {
        return profileRepository.findById(userId)
                .filter(UserStyleProfile::isEnabled)
                .map(UserStyleProfile::getProfile)
                .map(this::formatStylePrompt)
                .filter(prompt -> !prompt.isBlank());
    }

    private String formatStylePrompt(Map<String, String> profile) {
        StringBuilder builder = new StringBuilder();

        for (String field : PROFILE_FIELD_ORDER) {
            String value = profile.get(field);

            if (value == null
                    || "no_strong_preference".equals(value)) {
                continue;
            }

            if (builder.length() == 0) {
                builder.append(STYLE_PROMPT_HEADER);
            }

            builder.append("- ")
                    .append(field)
                    .append(": ")
                    .append(value)
                    .append('\n');
        }

        return builder.toString().trim();
    }

    @Transactional
    public StyleProfileResponse replace(
            UUID userId,
            int expectedVersion,
            Map<String, String> profile) {
        Map<String, String> validated = validate(profile);

        LockedProfile locked = provisionAndLock(userId);
        UserStyleProfile entity = locked.profile();

        if (entity.getVersion() != expectedVersion) {
            throw new VersionConflictException(entity.getVersion());
        }

        boolean changed = !entity.getProfile().equals(validated);
        entity.replaceProfile(validated);
        profileRepository.saveAndFlush(entity);
        if (changed) {
            timeline.record(userId, MemoryTimeline.Kind.PROFILE_EDITED);
        }

        return toResponse(entity);
    }

    @Transactional
    public MemorySettingsResponse updateSettings(
            UUID userId,
            boolean enabled) {
        LockedProfile locked = provisionAndLock(userId);
        UserStyleProfile entity = locked.profile();

        entity.setEnabled(enabled);
        profileRepository.saveAndFlush(entity);

        return new MemorySettingsResponse(
                entity.isEnabled(),
                entity.getVersion(),
                entity.getUpdatedAt());
    }

    @Transactional
    public void purge(UUID userId) {
        LockedProfile locked = provisionAndLock(userId);

        UserMemoryControl control = locked.control();
        control.incrementGeneration();
        controlRepository.saveAndFlush(control);

        UserStyleProfile profile = locked.profile();
        profile.purge();
        profileRepository.saveAndFlush(profile);

        candidateRepository.deleteByUserIdAndStatus(
                userId,
                MemoryCandidateStatus.PENDING
        );
        timeline.purge(userId);

        metrics.memoryPurged();
    }

    private LockedProfile provisionAndLock(UUID userId) {
        controlRepository.ensureExists(userId);
        profileRepository.ensureExists(userId);

        UserMemoryControl control = controlRepository
                .findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Memory control row was not created."));

        UserStyleProfile profile = profileRepository
                .findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Style profile row was not created."));

        return new LockedProfile(control, profile);
    }

    private Map<String, String> validate(
            Map<String, String> input) {
        if (input == null) {
            throw new InvalidRequestException(
                    "profile must not be null.");
        }

        Map<String, String> validated = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : input.entrySet()) {
            String field = entry.getKey();
            String value = entry.getValue();

            Set<String> allowed = ALLOWED_VALUES.get(field);

            if (allowed == null) {
                throw new InvalidRequestException(
                        "Unsupported profile field: " + field);
            }

            if (value == null || !allowed.contains(value)) {
                throw new InvalidRequestException(
                        "Invalid value for profile field: " + field);
            }

            validated.put(field, value);
        }

        return validated;
    }

    public static boolean isAllowedProfileValue(
            String field,
            String value) {
        if (field == null || value == null) {
            return false;
        }

        Set<String> allowed = ALLOWED_VALUES.get(field);

        return allowed != null && allowed.contains(value);
    }

    private StyleProfileResponse toResponse(UserStyleProfile profile) {
        return new StyleProfileResponse(
                profile.isEnabled(),
                profile.getVersion(),
                profile.getProfile(),
                profile.getUpdatedAt());
    }

    private record LockedProfile(
            UserMemoryControl control,
            UserStyleProfile profile) {
    }
}
