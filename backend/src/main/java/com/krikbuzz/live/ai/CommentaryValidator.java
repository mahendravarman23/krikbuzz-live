package com.krikbuzz.live.ai;

import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Strictly validates AI-generated commentary against stored ball facts so
 * invented player names, invented numbers, and speculative details are rejected.
 */
@Component
public class CommentaryValidator {

    private static final int MAX_COMMENTARY_LENGTH = 220;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+\\b");

    private static final Set<String> FORBIDDEN_SPECULATION_TERMS = Set.of(
            "weather", "rain", "wind", "humidity", "temperature", "pitch", "stadium",
            "crowd", "attendance", "kmph", "kph", "mph", "speed", "salary",
            "injured", "injury", "mid-off", "mid-on", "long-on", "long-off",
            "square leg", "fine leg", "third man", "gully", "slip", "yorker", "bouncer"
    );

    public ValidationOutcome validate(
            CommentaryInput input,
            String rawCommentary,
            Set<String> allKnownPlayerNames
    ) {
        if (rawCommentary == null || rawCommentary.isBlank()) {
            return ValidationOutcome.invalid("Commentary is blank");
        }
        if (rawCommentary.contains("\n") || rawCommentary.contains("\r")) {
            return ValidationOutcome.invalid("Commentary must be a single line");
        }

        String normalized = rawCommentary.trim().replaceAll("\\s+", " ");
        if (normalized.length() > MAX_COMMENTARY_LENGTH) {
            return ValidationOutcome.invalid("Commentary exceeds max length");
        }

        String lower = normalized.toLowerCase(Locale.ROOT);
        for (String term : FORBIDDEN_SPECULATION_TERMS) {
            if (containsWholeTerm(lower, term)) {
                return ValidationOutcome.invalid("Commentary contains unsupported term: " + term);
            }
        }

        Set<Integer> allowedNumbers = allowedNumbersFor(input);
        Matcher numberMatcher = NUMBER_PATTERN.matcher(normalized);
        while (numberMatcher.find()) {
            try {
                int found = Integer.parseInt(numberMatcher.group());
                if (!allowedNumbers.contains(found)) {
                    return ValidationOutcome.invalid("Commentary contains unsupported number: " + found);
                }
            } catch (NumberFormatException ex) {
                return ValidationOutcome.invalid("Commentary contains invalid number");
            }
        }

        if (allKnownPlayerNames != null && !allKnownPlayerNames.isEmpty()) {
            Set<String> allowedNamesLower = new HashSet<>();
            allowedNamesLower.add(input.batter().toLowerCase(Locale.ROOT));
            allowedNamesLower.add(input.bowler().toLowerCase(Locale.ROOT));
            if (input.dismissedPlayer() != null) {
                allowedNamesLower.add(input.dismissedPlayer().toLowerCase(Locale.ROOT));
            }

            Set<String> allowedTokens = new HashSet<>();
            for (String allowed : allowedNamesLower) {
                for (String token : allowed.split("\\s+")) {
                    if (token.length() >= 3) {
                        allowedTokens.add(token);
                    }
                }
            }

            for (String known : allKnownPlayerNames) {
                String knownLower = known.toLowerCase(Locale.ROOT);
                if (allowedNamesLower.contains(knownLower)) {
                    continue;
                }
                if (containsWholeTerm(lower, knownLower)) {
                    return ValidationOutcome.invalid("Commentary references unrelated player: " + known);
                }
                for (String token : knownLower.split("\\s+")) {
                    if (token.length() >= 4 && !allowedTokens.contains(token) && containsWholeTerm(lower, token)) {
                        return ValidationOutcome.invalid("Commentary references unrelated player token: " + token);
                    }
                }
            }
        }

        return ValidationOutcome.valid(normalized);
    }

    private Set<Integer> allowedNumbersFor(CommentaryInput input) {
        Set<Integer> allowed = new HashSet<>();
        allowed.add(input.batterRuns());
        allowed.add(input.extraRuns());
        allowed.add(input.totalRuns());
        allowed.add(input.scoreAfter());
        allowed.add(input.wicketsAfter());
        allowed.add(input.legalBallsAfter());
        allowed.add(input.overNumber());
        allowed.add(input.deliveryNumber());
        allowed.add(input.legalBallsAfter() / 6);
        allowed.add(input.legalBallsAfter() % 6);
        allowed.add(input.cycle());
        allowed.add(input.innings());
        return allowed;
    }

    private boolean containsWholeTerm(String haystackLower, String termLower) {
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(termLower) + "(?![a-z0-9])");
        return p.matcher(haystackLower).find();
    }

    public record ValidationOutcome(boolean valid, String normalizedCommentary, String reason) {
        public static ValidationOutcome valid(String normalized) {
            return new ValidationOutcome(true, normalized, null);
        }

        public static ValidationOutcome invalid(String reason) {
            return new ValidationOutcome(false, null, reason);
        }
    }
}
