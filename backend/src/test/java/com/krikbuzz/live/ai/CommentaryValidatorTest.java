package com.krikbuzz.live.ai;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.WicketType;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CommentaryValidatorTest {

    private final CommentaryValidator validator = new CommentaryValidator();
    private final Set<String> knownPlayers = Set.of(
            "Kabir Sawant",
            "Raghav Menon",
            "Aarav Kulkarni",
            "Vikram Nair"
    );

    private CommentaryInput sampleInput(boolean wicket, ExtraType extraType, int batterRuns, int extraRuns) {
        return new CommentaryInput(
                UUID.randomUUID(),
                "demo",
                1,
                1,
                12L,
                2,
                6,
                "1.6",
                "Kabir Sawant",
                "Raghav Menon",
                batterRuns,
                extraRuns,
                extraType,
                batterRuns + extraRuns,
                extraType != ExtraType.WIDE && extraType != ExtraType.NO_BALL,
                wicket,
                wicket ? WicketType.BOWLED : null,
                wicket ? "Kabir Sawant" : null,
                18,
                wicket ? 1 : 0,
                12
        );
    }

    @Test
    void acceptsGroundedBoundaryCommentary() {
        CommentaryInput input = sampleInput(false, ExtraType.NONE, 4, 0);
        var outcome = validator.validate(
                input,
                "Kabir Sawant scores 4 runs off Raghav Menon, taking the total to 18.",
                knownPlayers
        );
        assertThat(outcome.valid()).isTrue();
    }

    @Test
    void rejectsInventedNumbers() {
        CommentaryInput input = sampleInput(false, ExtraType.NONE, 1, 0);
        var outcome = validator.validate(
                input,
                "Kabir Sawant hits 6 runs to reach 99.",
                knownPlayers
        );
        assertThat(outcome.valid()).isFalse();
        assertThat(outcome.reason()).contains("unsupported number");
    }

    @Test
    void rejectsUnrelatedPlayerNames() {
        CommentaryInput input = sampleInput(false, ExtraType.NONE, 1, 0);
        var outcome = validator.validate(
                input,
                "Aarav Kulkarni takes 1 run off Raghav Menon.",
                knownPlayers
        );
        assertThat(outcome.valid()).isFalse();
        assertThat(outcome.reason()).contains("unrelated player");
    }

    @Test
    void rejectsSpeculativeFieldingOrWeatherTerms() {
        CommentaryInput input = sampleInput(false, ExtraType.NONE, 4, 0);
        var outcome = validator.validate(
                input,
                "Kabir Sawant drives through mid-off for 4 runs.",
                knownPlayers
        );
        assertThat(outcome.valid()).isFalse();
        assertThat(outcome.reason()).contains("unsupported term");
    }

    @Test
    void acceptsWicketAndExtrasDescriptions() {
        CommentaryInput wicketInput = sampleInput(true, ExtraType.NONE, 0, 0);
        assertThat(validator.validate(
                wicketInput,
                "Wicket! Kabir Sawant is bowled by Raghav Menon, score 18 for 1.",
                knownPlayers
        ).valid()).isTrue();

        CommentaryInput wideInput = sampleInput(false, ExtraType.WIDE, 0, 1);
        assertThat(validator.validate(
                wideInput,
                "Wide delivery by Raghav Menon adds 1 extra run.",
                knownPlayers
        ).valid()).isTrue();
    }
}
