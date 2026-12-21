package com.krikbuzz.live.persistence;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.ChatMessage;
import com.krikbuzz.live.entity.CommentaryStatus;
import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.ModerationStatus;
import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionBucket;
import com.krikbuzz.live.entity.Team;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.PlayerRepository;
import com.krikbuzz.live.repository.PredictionRepository;
import com.krikbuzz.live.repository.TeamRepository;
import com.krikbuzz.live.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("postgres-it")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class DatabasePersistenceIntegrationTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private PlayerRepository playerRepository;
    @Autowired
    private MatchRepository matchRepository;
    @Autowired
    private MatchCycleRepository matchCycleRepository;
    @Autowired
    private InningsRepository inningsRepository;
    @Autowired
    private BallRepository ballRepository;
    @Autowired
    private PredictionRepository predictionRepository;
    @Autowired
    private ChatMessageRepository chatMessageRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanupTestRows() {
        chatMessageRepository.deleteAll();
        predictionRepository.deleteAll();
        ballRepository.deleteAll();
        jdbcTemplate.execute("DELETE FROM leaderboard");
        userRepository.deleteAll();
    }

    @Test
    void seedDataAndHibernateValidationAreConsistent() {
        List<Team> teams = teamRepository.findAll();
        assertThat(teams).hasSize(2);

        Team mum = teamRepository.findByShortName("MUM").orElseThrow();
        Team blr = teamRepository.findByShortName("BLR").orElseThrow();
        assertThat(playerRepository.countByTeamId(mum.getId())).isEqualTo(11);
        assertThat(playerRepository.countByTeamId(blr.getId())).isEqualTo(11);

        Match demo = matchRepository.findById("demo").orElseThrow();
        assertThat(demo.getOversPerInnings()).isEqualTo(10);
        assertThat(demo.getCurrentCycle()).isEqualTo(1);
        assertThat(demo.getLastSeq()).isEqualTo(0L);

        MatchCycle cycle = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 1).orElseThrow();
        Innings innings = inningsRepository.findByMatchCycleIdAndInningsNumber(cycle.getId(), 1).orElseThrow();
        assertThat(innings.getStriker()).isNotNull();
        assertThat(innings.getNonStriker()).isNotNull();
        assertThat(innings.getCurrentBowler()).isNotNull();
        assertThat(innings.getOversDisplay()).isEqualTo("0.0");
        assertThat(ballRepository.count()).isZero();
    }

    @Test
    void enforcesCaseInsensitiveUniqueEmailAndValidUserRole() {
        userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                "Alice Fan",
                "Alice@Example.com",
                "$2a$10$hashedpasswordplaceholder",
                UserRole.FAN
        ));

        User duplicate = new User(
                UUID.randomUUID(),
                "Alice Clone",
                "alice@example.com",
                "$2a$10$hashedpasswordplaceholder",
                UserRole.FAN
        );

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO users (id, name, email, password_hash, role) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), "Bad Role", "badrole@example.com", "hash", "SUPERUSER"
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enforcesMatchSequenceUniquenessAndOrderedReplay() {
        Match demo = matchRepository.findById("demo").orElseThrow();
        MatchCycle cycle = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 1).orElseThrow();
        Innings innings = inningsRepository.findByMatchCycleIdAndInningsNumber(cycle.getId(), 1).orElseThrow();

        Ball b1 = new Ball(
                UUID.randomUUID(), demo, cycle, innings, 1L, 1, 1,
                innings.getStriker(), innings.getNonStriker(), innings.getCurrentBowler(),
                1, 0, ExtraType.NONE, 1, true, false, null, null,
                1, 0, 1, CommentaryStatus.PENDING
        );
        // Illegal wide delivery: legal_balls_after stays 1
        Ball b2 = new Ball(
                UUID.randomUUID(), demo, cycle, innings, 2L, 1, 2,
                innings.getStriker(), innings.getNonStriker(), innings.getCurrentBowler(),
                0, 1, ExtraType.WIDE, 1, false, false, null, null,
                2, 0, 1, CommentaryStatus.PENDING
        );
        Ball b3 = new Ball(
                UUID.randomUUID(), demo, cycle, innings, 3L, 1, 3,
                innings.getStriker(), innings.getNonStriker(), innings.getCurrentBowler(),
                4, 0, ExtraType.NONE, 4, true, false, null, null,
                6, 0, 2, CommentaryStatus.READY
        );
        ballRepository.saveAllAndFlush(List.of(b1, b2, b3));

        Ball duplicateSeq = new Ball(
                UUID.randomUUID(), demo, cycle, innings, 2L, 1, 4,
                innings.getStriker(), innings.getNonStriker(), innings.getCurrentBowler(),
                0, 0, ExtraType.NONE, 0, true, false, null, null,
                6, 0, 3, CommentaryStatus.PENDING
        );
        assertThatThrownBy(() -> ballRepository.saveAndFlush(duplicateSeq))
                .isInstanceOf(DataIntegrityViolationException.class);

        List<Ball> replay = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(
                "demo", 1L, PageRequest.of(0, 10)
        );
        assertThat(replay).extracting(Ball::getSeq).containsExactly(2L, 3L);
        assertThat(replay.get(0).isLegal()).isFalse();
    }

    @Test
    void rejectsDuplicatePredictionForSameUserInningsAndOver() {
        User user = userRepository.saveAndFlush(new User(
                UUID.randomUUID(), "Bob Fan", "bob@example.com", "hash", UserRole.FAN
        ));
        Match demo = matchRepository.findById("demo").orElseThrow();
        MatchCycle cycle = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 1).orElseThrow();
        Innings innings = inningsRepository.findByMatchCycleIdAndInningsNumber(cycle.getId(), 1).orElseThrow();

        predictionRepository.saveAndFlush(new Prediction(
                UUID.randomUUID(), user, demo, cycle, innings, 1, PredictionBucket.SIX_TO_TEN
        ));

        Prediction duplicate = new Prediction(
                UUID.randomUUID(), user, demo, cycle, innings, 1, PredictionBucket.ELEVEN_PLUS
        );
        assertThatThrownBy(() -> predictionRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enforcesScoreWicketAndLeaderboardConstraints() {
        MatchCycle cycle = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 1).orElseThrow();
        Innings innings = inningsRepository.findByMatchCycleIdAndInningsNumber(cycle.getId(), 1).orElseThrow();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE innings SET wickets = 11 WHERE id = ?", innings.getId()
        )).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE innings SET total_runs = -1 WHERE id = ?", innings.getId()
        )).isInstanceOf(DataIntegrityViolationException.class);

        User user = userRepository.saveAndFlush(new User(
                UUID.randomUUID(), "Charlie Fan", "charlie@example.com", "hash", UserRole.FAN
        ));
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO leaderboard (id, user_id, match_id, total_points, predictions_count, correct_predictions) VALUES (?, ?, 'demo', -5, 1, 0)",
                UUID.randomUUID(), user.getId()
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void filtersApprovedChatMessagesChronologically() {
        User user = userRepository.saveAndFlush(new User(
                UUID.randomUUID(), "Dana Fan", "dana@example.com", "hash", UserRole.FAN
        ));
        Match demo = matchRepository.findById("demo").orElseThrow();

        chatMessageRepository.saveAllAndFlush(List.of(
                new ChatMessage(UUID.randomUUID(), demo, user, "Pending message", ModerationStatus.PENDING),
                new ChatMessage(UUID.randomUUID(), demo, user, "Great opening over!", ModerationStatus.APPROVED)
        ));

        List<ChatMessage> approved = chatMessageRepository.findByMatchIdAndModerationStatusOrderByCreatedAtDesc(
                "demo", ModerationStatus.APPROVED, PageRequest.of(0, 10)
        );
        assertThat(approved).hasSize(1);
        assertThat(approved.get(0).getText()).isEqualTo("Great opening over!");
    }
}
