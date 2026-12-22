package com.krikbuzz.live.ai;

/**
 * Structured moderation classification returned by Gemini.
 */
public record ModerationResult(
        boolean allowed,
        String category,
        String reason
) {
}
