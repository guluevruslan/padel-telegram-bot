package padel.engine;

import org.junit.jupiter.api.Test;
import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.Scoring;
import padel.domain.ScoringType;
import padel.domain.Standing;
import padel.domain.Standings;
import padel.domain.Tournament;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TournamentServiceTest {
    private static final Scoring RACE_TO_21 = new Scoring(ScoringType.RACE_TO, 21);
    private static final Scoring TOTAL_21 = new Scoring(ScoringType.TOTAL, 21);

    private static TournamentService service() {
        return new TournamentService(new Random(2026));
    }

    private static List<String> names(int n) {
        List<String> names = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            names.add("Игрок" + i);
        }
        return names;
    }

    private static Score score(Scoring scoring, int variant) {
        int n = scoring.points();
        if (scoring.type() == ScoringType.RACE_TO) {
            return variant % 2 == 0 ? new Score(n, variant % n) : new Score(variant % n, n);
        }
        int second = variant % (n + 1);
        return new Score(n - second, second);
    }

    private static Round current(Tournament t) {
        return t.rounds().get(t.rounds().size() - 1);
    }

    private static Score scoreOf(Tournament t, int round, int court) {
        for (Round r : t.rounds()) {
            if (r.number() == round) {
                for (Match match : r.matches()) {
                    if (match.court() == court) {
                        return match.score();
                    }
                }
            }
        }
        throw new AssertionError("no round " + round + " with court " + court);
    }

    @Test
    void startCreatesFirstRoundInBothModes() {
        TournamentService service = service();

        Tournament americano = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));
        assertThat(americano.mode()).isEqualTo(Mode.AMERICANO);
        assertThat(americano.finished()).isFalse();
        assertThat(americano.players()).extracting(Player::id).containsExactly(0, 1, 2, 3);
        assertThat(americano.players()).extracting(Player::name)
                .containsExactly("Игрок0", "Игрок1", "Игрок2", "Игрок3");
        assertThat(americano.rounds()).hasSize(1);
        assertThat(americano.rounds().get(0).number()).isEqualTo(1);
        assertThat(americano.rounds().get(0).matches()).isEqualTo(americano.schedule().get(0).matches());
        assertThat(americano.rounds().get(0).matches()).hasSize(1);
        assertThat(americano.rounds().get(0).isComplete()).isFalse();

        Tournament mexicano = service.start(Mode.MEXICANO, TOTAL_21, 1, names(4));
        assertThat(mexicano.mode()).isEqualTo(Mode.MEXICANO);
        assertThat(mexicano.schedule()).isEmpty();
        assertThat(mexicano.rounds()).hasSize(1);
        assertThat(mexicano.rounds().get(0).number()).isEqualTo(1);
        assertThat(mexicano.rounds().get(0).matches()).hasSize(1);
        assertThat(mexicano.rounds().get(0).isComplete()).isFalse();
    }

    @Test
    void startStripsNames() {
        Tournament t = service().start(Mode.AMERICANO, RACE_TO_21, 1,
                List.of("  Аня ", "Борис", "Вика", "Глеб"));
        assertThat(t.players()).extracting(Player::name)
                .containsExactly("Аня", "Борис", "Вика", "Глеб");
    }

    @Test
    void startRejectsWrongPlayerCount() {
        TournamentService service = service();
        assertThatThrownBy(() -> service.start(Mode.AMERICANO, RACE_TO_21, 1, names(3)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("4");
        assertThatThrownBy(() -> service.start(Mode.MEXICANO, RACE_TO_21, 1, names(17)))
                .isInstanceOf(TournamentException.class);
    }

    @Test
    void startRejectsBadNames() {
        TournamentService service = service();

        List<String> withEmpty = names(4);
        withEmpty.set(1, "   ");
        assertThatThrownBy(() -> service.start(Mode.AMERICANO, RACE_TO_21, 1, withEmpty))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("empty");

        List<String> withLong = names(4);
        withLong.set(0, "x".repeat(31));
        assertThatThrownBy(() -> service.start(Mode.AMERICANO, RACE_TO_21, 1, withLong))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("30");

        List<String> withDuplicate = names(4);
        withDuplicate.set(3, "игрок1");
        assertThatThrownBy(() -> service.start(Mode.AMERICANO, RACE_TO_21, 1, withDuplicate))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("Duplicate");
    }

    @Test
    void startRejectsWrongCourts() {
        TournamentService service = service();
        assertThatThrownBy(() -> service.start(Mode.AMERICANO, RACE_TO_21, 0, names(4)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("1");
        assertThatThrownBy(() -> service.start(Mode.AMERICANO, RACE_TO_21, 5, names(4)))
                .isInstanceOf(TournamentException.class);
    }

    @Test
    void scoreAcceptanceFollowsScoringIsValid() {
        for (Scoring scoring : List.of(RACE_TO_21, TOTAL_21)) {
            TournamentService service = service();
            Tournament t = service.start(Mode.AMERICANO, scoring, 1, names(4));
            for (int first = -1; first <= 23; first++) {
                for (int second = -1; second <= 23; second++) {
                    Score score = new Score(first, second);
                    if (scoring.isValid(first, second)) {
                        Tournament updated = service.recordScore(t, 1, 1, score);
                        assertThat(updated.rounds().get(0).matches().get(0).score())
                                .as("scoring %s, score %d:%d", scoring, first, second)
                                .isEqualTo(score);
                    } else {
                        final Score invalid = score;
                        assertThatThrownBy(() -> service.recordScore(t, 1, 1, invalid))
                                .as("scoring %s, score %d:%d", scoring, first, second)
                                .isInstanceOf(TournamentException.class)
                                .hasMessageContaining("Invalid match score");
                    }
                }
            }
        }
    }

    @Test
    void rejectsScoreInvalidForScoring() {
        TournamentService service = service();

        Tournament race = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));
        for (Score bad : List.of(
                new Score(20, 18), new Score(21, 21), new Score(22, 5),
                new Score(10, 10), new Score(-1, 21), new Score(21, -1), new Score(21, 22))) {
            final Score score = bad;
            assertThatThrownBy(() -> service.recordScore(race, 1, 1, score))
                    .isInstanceOf(TournamentException.class);
        }

        Tournament total = service.start(Mode.MEXICANO, TOTAL_21, 1, names(4));
        for (Score bad : List.of(
                new Score(14, 8), new Score(21, 1), new Score(0, 0),
                new Score(-1, 22), new Score(22, -1))) {
            final Score score = bad;
            assertThatThrownBy(() -> service.recordScore(total, 1, 1, score))
                    .isInstanceOf(TournamentException.class);
        }
    }

    @Test
    void correctsScoreOfCurrentRoundButNotOfPastRounds() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));

        t = service.recordScore(t, 1, 1, new Score(21, 10));
        t = service.recordScore(t, 1, 1, new Score(21, 15));
        assertThat(scoreOf(t, 1, 1)).isEqualTo(new Score(21, 15));

        t = service.nextRound(t);
        assertThat(t.rounds()).hasSize(2);
        final Tournament withSecond = t;

        assertThatThrownBy(() -> service.recordScore(withSecond, 1, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("past round");
        assertThat(scoreOf(withSecond, 1, 1)).as("past round score did not change").isEqualTo(new Score(21, 15));

        t = service.recordScore(withSecond, 2, 1, new Score(21, 5));
        t = service.recordScore(t, 2, 1, new Score(21, 6));
        assertThat(scoreOf(t, 2, 1)).isEqualTo(new Score(21, 6));
    }

    @Test
    void rejectsUnknownRoundAndCourt() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));

        assertThatThrownBy(() -> service.recordScore(t, 2, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("2");
        assertThatThrownBy(() -> service.recordScore(t, 9, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class);
        assertThatThrownBy(() -> service.recordScore(t, 1, 2, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("court");
    }

    @Test
    void correctScoreChangesPastAndCompleteCurrentRoundOnly() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 2, names(8));
        t = service.recordScore(t, 1, 1, new Score(21, 10));
        t = service.recordScore(t, 1, 2, new Score(21, 5));
        t = service.nextRound(t);
        t = service.recordScore(t, 2, 1, new Score(21, 3));
        t = service.recordScore(t, 2, 2, new Score(21, 7));
        assertThat(current(t).isComplete()).isTrue();
        Tournament before = t;

        Tournament afterPast = service.correctScore(before, 1, 1, new Score(21, 0));

        assertThat(scoreOf(afterPast, 1, 1)).isEqualTo(new Score(21, 0));
        assertThat(scoreOf(afterPast, 1, 2)).isEqualTo(new Score(21, 5));
        assertThat(afterPast.rounds().get(1)).isEqualTo(before.rounds().get(1));
        assertThat(afterPast.rounds().get(0).resting()).isEqualTo(before.rounds().get(0).resting());
        assertThat(afterPast.players()).isEqualTo(before.players());
        assertThat(afterPast.schedule()).isEqualTo(before.schedule());
        assertThat(afterPast.mode()).isEqualTo(before.mode());
        assertThat(afterPast.scoring()).isEqualTo(before.scoring());
        assertThat(scoreOf(before, 1, 1)).isEqualTo(new Score(21, 10));

        Tournament afterCurrent = service.correctScore(afterPast, 2, 2, new Score(21, 1));

        assertThat(scoreOf(afterCurrent, 2, 2)).isEqualTo(new Score(21, 1));
        assertThat(afterCurrent.rounds().get(0)).isEqualTo(afterPast.rounds().get(0));
        assertThat(scoreOf(afterCurrent, 2, 1)).isEqualTo(new Score(21, 3));
        assertThat(afterCurrent.players()).isEqualTo(before.players());
        assertThat(afterCurrent.schedule()).isEqualTo(before.schedule());
        assertThat(scoreOf(afterPast, 2, 2)).isEqualTo(new Score(21, 7));
    }

    @Test
    void correctScoreRejectsFinishedMissingIncompleteCourtAndInvalidScore() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 2, names(8));
        t = service.recordScore(t, 1, 1, new Score(21, 10));
        final Tournament half = t;

        assertThatThrownBy(() -> service.correctScore(half, 1, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("not fully entered");
        assertThatThrownBy(() -> service.correctScore(half, 0, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("has no round");
        assertThatThrownBy(() -> service.correctScore(half, 9, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("has no round");
        assertThat(half.rounds().get(0).matches().get(0).score()).isEqualTo(new Score(21, 10));

        t = service.recordScore(t, 1, 2, new Score(21, 4));
        final Tournament complete = t;

        assertThatThrownBy(() -> service.correctScore(complete, 1, 3, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("court");
        for (Score bad : List.of(new Score(20, 10), new Score(21, 21), new Score(22, 5), new Score(10, 22))) {
            final Score score = bad;
            assertThatThrownBy(() -> service.correctScore(complete, 1, 1, score))
                    .as("RACE_TO %d:%d", bad.first(), bad.second())
                    .isInstanceOf(TournamentException.class)
                    .hasMessageContaining("Invalid match score");
        }
        assertThat(scoreOf(complete, 1, 1)).isEqualTo(new Score(21, 10));

        Tournament done = service.finish(complete);
        assertThatThrownBy(() -> service.correctScore(done, 1, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("already finished");
    }

    @Test
    void correctScoreRejectsInvalidTotalScore() {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, TOTAL_21, 1, names(4));
        t = service.recordScore(t, 1, 1, new Score(14, 7));
        final Tournament complete = t;

        for (Score bad : List.of(new Score(14, 8), new Score(21, 1), new Score(0, 0), new Score(-1, 22))) {
            final Score score = bad;
            assertThatThrownBy(() -> service.correctScore(complete, 1, 1, score))
                    .as("TOTAL %d:%d", bad.first(), bad.second())
                    .isInstanceOf(TournamentException.class)
                    .hasMessageContaining("Invalid match score");
        }
        assertThatThrownBy(() -> service.correctScore(complete, 1, 1, new Score(5, 5)))
                .isInstanceOf(TournamentException.class);
        assertThat(scoreOf(complete, 1, 1)).isEqualTo(new Score(14, 7));
    }

    @Test
    void correctScoreKeepsCompositionsOfLaterMexicanoRounds() {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, TOTAL_21, 2, names(8));
        t = scoreCurrent(service, t, new Score(14, 7));
        t = service.nextRound(t);
        t = scoreCurrent(service, t, new Score(12, 9));
        t = service.nextRound(t);
        assertThat(current(t).number()).isEqualTo(3);
        String second = composition(t.rounds().get(1));
        String third = composition(t.rounds().get(2));

        Tournament after = service.correctScore(t, 1, 1, new Score(20, 1));

        assertThat(composition(after.rounds().get(1))).isEqualTo(second);
        assertThat(composition(after.rounds().get(2))).isEqualTo(third);
        assertThat(scoreOf(after, 1, 1)).isEqualTo(new Score(20, 1));
        assertThat(scoreOf(after, 2, 1)).isEqualTo(new Score(12, 9));
        assertThat(current(after).isComplete()).isFalse();
    }

    @Test
    void nextRoundRejectsIncompleteScores() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 2, names(8));
        t = service.recordScore(t, 1, 1, new Score(21, 10));
        final Tournament half = t;

        assertThat(service.canAdvance(half)).isFalse();
        assertThatThrownBy(() -> service.nextRound(half))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("enter the score");
        assertThat(half.rounds()).hasSize(1);

        t = service.recordScore(t, 1, 2, new Score(21, 4));
        assertThat(service.canAdvance(t)).isTrue();
        Tournament next = service.nextRound(t);
        assertThat(next.rounds()).hasSize(2);
        assertThat(current(next).number()).isEqualTo(2);
    }

    @Test
    void mexicanoNextRoundRejectsIncompleteScores() {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, TOTAL_21, 2, names(8));
        t = service.recordScore(t, 1, 1, new Score(12, 9));
        final Tournament half = t;

        assertThat(service.canAdvance(half)).isFalse();
        assertThatThrownBy(() -> service.nextRound(half)).isInstanceOf(TournamentException.class);
        assertThat(half.rounds()).hasSize(1);
    }

    @Test
    void americanoAfterLastRoundCanAdvanceIsFalseAndNextRoundRejected() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));
        assertThat(t.schedule()).hasSize(3);

        for (int round = 1; round <= 3; round++) {
            if (round > 1) {
                assertThat(service.canAdvance(t)).as("before round %d", round).isTrue();
                t = service.nextRound(t);
            }
            t = service.recordScore(t, round, 1, new Score(21, round));
        }

        assertThat(t.rounds()).hasSize(3);
        final Tournament last = t;
        assertThat(service.canAdvance(last)).isFalse();
        assertThatThrownBy(() -> service.nextRound(last))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("last round");
    }

    @Test
    void americanoNextRoundComesFromSchedule() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 2, names(8));
        for (Match match : current(t).matches()) {
            t = service.recordScore(t, 1, match.court(), new Score(21, 3));
        }
        Tournament next = service.nextRound(t);
        assertThat(current(next)).isEqualTo(t.schedule().get(1));
    }

    @Test
    void finishRemovesIncompleteLastRoundAndSetsFinished() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));
        t = service.recordScore(t, 1, 1, new Score(21, 10));
        t = service.nextRound(t);

        Tournament done = service.finish(t);
        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(1);
        assertThat(done.rounds().get(0).number()).isEqualTo(1);
        assertThat(scoreOf(done, 1, 1)).isEqualTo(new Score(21, 10));
    }

    @Test
    void finishRemovesUncompletedFirstRoundCompletely() {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, TOTAL_21, 1, names(4));

        Tournament done = service.finish(t);
        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).isEmpty();
    }

    @Test
    void finishKeepsCompletedLastRound() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));
        t = service.recordScore(t, 1, 1, new Score(21, 10));

        Tournament done = service.finish(t);
        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(1);
        assertThat(scoreOf(done, 1, 1)).isEqualTo(new Score(21, 10));
    }

    @Test
    void finishKeepsCompletedLastRoundInBothModes() {
        for (Mode mode : List.of(Mode.AMERICANO, Mode.MEXICANO)) {
            TournamentService service = service();
            Tournament t = service.start(mode, TOTAL_21, 2, names(8));
            for (Match match : List.copyOf(current(t).matches())) {
                t = service.recordScore(t, 1, match.court(), new Score(14, 7));
            }

            Tournament done = service.finish(t);

            assertThat(done.finished()).as("mode %s", mode).isTrue();
            assertThat(done.rounds()).as("mode %s", mode).hasSize(1);
            assertThat(current(done).number()).isEqualTo(1);
            assertThat(current(done).matches()).hasSize(2);
            assertThat(current(done).isComplete()).isTrue();
            assertThat(scoreOf(done, 1, 1)).isEqualTo(new Score(14, 7));
            assertThat(scoreOf(done, 1, 2)).isEqualTo(new Score(14, 7));
        }
    }

    @Test
    void finishKeepsOnlyScoredMatchOfIncompleteMexicanoRound() {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, TOTAL_21, 2, names(8));
        Round before = current(t);
        Match entered = before.matches().get(1);
        assertThat(entered.court()).isEqualTo(2);
        t = service.recordScore(t, 1, 2, new Score(14, 7));

        assertThat(Standings.of(t)).allSatisfy(standing -> assertThat(standing.played()).isZero());

        Tournament done = service.finish(t);

        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(1);
        Round kept = done.rounds().get(0);
        assertThat(kept.number()).isEqualTo(1);
        assertThat(kept.matches()).containsExactly(entered.withScore(new Score(14, 7)));
        assertThat(kept.resting()).isEqualTo(before.resting());
        assertThat(kept.isComplete()).isTrue();

        List<String> firstPair = List.of(entered.first().a().name(), entered.first().b().name());
        List<String> secondPair = List.of(entered.second().a().name(), entered.second().b().name());
        List<Standing> standings = Standings.of(done);
        assertThat(standings).extracting(Standing::played).containsExactly(1, 1, 1, 1, 0, 0, 0, 0);
        for (Standing standing : standings) {
            String name = standing.player().name();
            if (firstPair.contains(name)) {
                assertThat(standing.points()).as(name).isEqualTo(14);
            } else if (secondPair.contains(name)) {
                assertThat(standing.points()).as(name).isEqualTo(7);
            } else {
                assertThat(standing.points()).as(name).isZero();
            }
        }
    }

    @Test
    void finishRemovesPartiallyScoredAmericanoRoundEntirely() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 2, names(8));
        for (Match match : List.copyOf(current(t).matches())) {
            t = service.recordScore(t, 1, match.court(), new Score(21, 3));
        }
        t = service.nextRound(t);
        t = service.recordScore(t, 2, 1, new Score(21, 10));

        Tournament done = service.finish(t);

        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(1);
        assertThat(current(done).number()).isEqualTo(1);
        assertThat(current(done).matches()).hasSize(2);
        List<Standing> standings = Standings.of(done);
        assertThat(standings).extracting(Standing::played).containsOnly(1);
        assertThat(standings).extracting(Standing::points)
                .containsExactlyInAnyOrder(21, 21, 21, 21, 3, 3, 3, 3);
    }

    @Test
    void finishRemovesMexicanoLastRoundWithoutAnyScore() {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, TOTAL_21, 2, names(8));
        for (Match match : List.copyOf(current(t).matches())) {
            t = service.recordScore(t, 1, match.court(), new Score(14, 7));
        }
        t = service.nextRound(t);
        assertThat(current(t).isComplete()).isFalse();

        Tournament done = service.finish(t);

        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(1);
        assertThat(current(done).number()).isEqualTo(1);
        assertThat(Standings.of(done)).extracting(Standing::played).containsOnly(1);
    }

    @Test
    void rejectsChangesAfterFinish() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(4));
        t = service.recordScore(t, 1, 1, new Score(21, 10));
        Tournament done = service.finish(t);

        assertThatThrownBy(() -> service.recordScore(done, 1, 1, new Score(21, 0)))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("already finished");
        assertThatThrownBy(() -> service.nextRound(done))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("already finished");
        assertThatThrownBy(() -> service.finish(done))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("already finished");
        assertThat(service.canAdvance(done)).isFalse();
    }

    private static Tournament scoreCurrent(TournamentService service, Tournament t, Score score) {
        Round round = current(t);
        for (Match match : List.copyOf(round.matches())) {
            t = service.recordScore(t, round.number(), match.court(), score);
        }
        return t;
    }

    private static List<String> compositions(List<Round> rounds) {
        return rounds.stream().map(TournamentServiceTest::composition).toList();
    }

    private static String composition(Round round) {
        StringBuilder text = new StringBuilder();
        for (Match match : round.matches()) {
            text.append(match.court()).append(':')
                    .append(match.first().a().id()).append(',').append(match.first().b().id())
                    .append('-')
                    .append(match.second().a().id()).append(',').append(match.second().b().id())
                    .append(';');
        }
        text.append('|');
        for (Player player : round.resting()) {
            text.append(player.id()).append(',');
        }
        return text.toString();
    }

    private static void assertScheduleInvariants(Tournament t) {
        assertThat(t.schedule()).extracting(Round::number)
                .containsExactlyElementsOf(range(1, t.schedule().size()));
        assertThat(t.rounds()).extracting(Round::number)
                .containsExactlyElementsOf(range(1, t.rounds().size()));
        for (int i = 0; i < t.rounds().size(); i++) {
            assertThat(composition(t.rounds().get(i)))
                    .as("round %d starts the schedule", i + 1)
                    .isEqualTo(composition(t.schedule().get(i)));
        }
    }

    private static List<Integer> range(int from, int to) {
        List<Integer> numbers = new ArrayList<>(to - from + 1);
        for (int number = from; number <= to; number++) {
            numbers.add(number);
        }
        return numbers;
    }

    @Test
    void chooseRoundStartsChosenAfterCompleteCurrentAndRenumbersSchedule() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(5));
        assertThat(t.schedule()).hasSize(5);
        t = scoreCurrent(service, t, new Score(21, 3));
        t = service.nextRound(t);
        t = scoreCurrent(service, t, new Score(21, 5));
        assertThat(current(t).number()).isEqualTo(2);
        List<Round> before = t.schedule();
        Round former5 = before.get(4);

        Tournament chosen = service.chooseRound(t, 5);

        assertThat(chosen.rounds()).hasSize(3);
        assertThat(current(chosen).number()).isEqualTo(3);
        assertThat(composition(current(chosen))).isEqualTo(composition(former5));
        assertThat(current(chosen).isComplete()).isFalse();
        assertThat(composition(chosen.schedule().get(2))).isEqualTo(composition(former5));
        assertThat(composition(chosen.schedule().get(3))).isEqualTo(composition(before.get(2)));
        assertThat(composition(chosen.schedule().get(4))).isEqualTo(composition(before.get(3)));
        assertThat(scoreOf(chosen, 1, 1)).isEqualTo(new Score(21, 3));
        assertThat(scoreOf(chosen, 2, 1)).isEqualTo(new Score(21, 5));
        assertThat(compositions(chosen.schedule()))
                .containsExactlyInAnyOrderElementsOf(compositions(before));
        assertScheduleInvariants(chosen);
    }

    @Test
    void chooseRoundReplacesScorelessCurrentAndWorksForFirstRound() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(5));
        t = scoreCurrent(service, t, new Score(21, 3));
        t = service.nextRound(t);
        t = scoreCurrent(service, t, new Score(21, 5));
        t = service.nextRound(t);
        assertThat(current(t).number()).isEqualTo(3);
        List<Round> before = t.schedule();
        Round former5 = before.get(4);

        Tournament chosen = service.chooseRound(t, 5);

        assertThat(chosen.rounds()).hasSize(3);
        assertThat(current(chosen).number()).isEqualTo(3);
        assertThat(composition(current(chosen))).isEqualTo(composition(former5));
        assertThat(composition(chosen.schedule().get(2))).isEqualTo(composition(former5));
        assertThat(composition(chosen.schedule().get(3))).isEqualTo(composition(before.get(2)));
        assertThat(composition(chosen.schedule().get(4))).isEqualTo(composition(before.get(3)));
        assertThat(scoreOf(chosen, 1, 1)).isEqualTo(new Score(21, 3));
        assertThat(scoreOf(chosen, 2, 1)).isEqualTo(new Score(21, 5));
        assertThat(compositions(chosen.schedule()))
                .containsExactlyInAnyOrderElementsOf(compositions(before));
        assertScheduleInvariants(chosen);

        Tournament fresh = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(5));
        List<Round> freshBefore = fresh.schedule();
        Tournament replacedFirst = service.chooseRound(fresh, 5);

        assertThat(replacedFirst.rounds()).hasSize(1);
        assertThat(current(replacedFirst).number()).isEqualTo(1);
        assertThat(composition(current(replacedFirst)))
                .isEqualTo(composition(freshBefore.get(4)));
        assertThat(composition(replacedFirst.schedule().get(0)))
                .isEqualTo(composition(freshBefore.get(4)));
        assertThat(composition(replacedFirst.schedule().get(1)))
                .isEqualTo(composition(freshBefore.get(0)));
        assertThat(compositions(replacedFirst.schedule()))
                .containsExactlyInAnyOrderElementsOf(compositions(freshBefore));
        assertScheduleInvariants(replacedFirst);
    }

    @Test
    void chooseRoundRejectsPartialScoresAndChangesNothing() {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 2, names(8));
        t = scoreCurrent(service, t, new Score(21, 3));
        t = service.nextRound(t);
        t = service.recordScore(t, 2, 1, new Score(21, 10));
        Tournament before = t;

        assertThatThrownBy(() -> service.chooseRound(before, 4))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("enter the score");
        assertThat(t).isEqualTo(before);
    }

    @Test
    void chooseRoundRejectsMexicanoFinishedStartedAndMissingRounds() {
        TournamentService service = service();

        Tournament mexicano = service.start(Mode.MEXICANO, TOTAL_21, 1, names(5));
        assertThatThrownBy(() -> service.chooseRound(mexicano, 1))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("Americano");

        Tournament americano = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(5));
        assertThatThrownBy(() -> service.chooseRound(americano, 1))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("already started");
        assertThatThrownBy(() -> service.chooseRound(americano, 0))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("schedule");
        assertThatThrownBy(() -> service.chooseRound(americano, -1))
                .isInstanceOf(TournamentException.class);
        assertThatThrownBy(() -> service.chooseRound(americano, 6))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("schedule");

        Tournament finished = service.finish(americano);
        assertThatThrownBy(() -> service.chooseRound(finished, 2))
                .isInstanceOf(TournamentException.class)
                .hasMessageContaining("already finished");
    }

    @Test
    void chooseRoundKeepsInvariantsForEveryTarget() {
        for (int target : List.of(2, 3, 5)) {
            TournamentService service = service();
            Tournament t = service.start(Mode.AMERICANO, RACE_TO_21, 1, names(5));
            t = scoreCurrent(service, t, new Score(21, 3));
            List<Round> before = t.schedule();

            Tournament chosen = service.chooseRound(t, target);

            assertThat(compositions(chosen.schedule()))
                    .as("target %d", target)
                    .containsExactlyInAnyOrderElementsOf(compositions(before));
            assertScheduleInvariants(chosen);
            assertThat(chosen.rounds()).hasSize(2);
            assertThat(composition(current(chosen)))
                    .as("target %d", target)
                    .isEqualTo(composition(before.get(target - 1)));
        }
    }

    @Test
    void fullAmericanoTournamentWithRaceTo() {
        playFullAmericano(new Scoring(ScoringType.RACE_TO, 16));
    }

    @Test
    void fullAmericanoTournamentWithTotal() {
        playFullAmericano(new Scoring(ScoringType.TOTAL, 15));
    }

    @Test
    void fullMexicanoTournamentWithRaceTo() {
        playFullMexicano(new Scoring(ScoringType.RACE_TO, 16));
    }

    @Test
    void fullMexicanoTournamentWithTotal() {
        playFullMexicano(new Scoring(ScoringType.TOTAL, 15));
    }

    private static void playFullAmericano(Scoring scoring) {
        TournamentService service = service();
        Tournament t = service.start(Mode.AMERICANO, scoring, 1, names(5));
        int total = t.schedule().size();
        assertThat(total).isEqualTo(5);

        for (int round = 1; round <= total; round++) {
            if (round > 1) {
                t = service.nextRound(t);
            }
            Round current = current(t);
            assertThat(current.number()).isEqualTo(round);
            int variant = 0;
            for (Match match : current.matches()) {
                t = service.recordScore(t, round, match.court(), score(scoring, variant++));
            }
            if (round < total) {
                assertThat(service.canAdvance(t)).as("after round %d", round).isTrue();
            }
        }

        assertThat(t.rounds()).hasSize(total);
        for (Round round : t.rounds()) {
            assertThat(round.isComplete()).isTrue();
        }
        assertThat(service.canAdvance(t)).isFalse();
        final Tournament complete = t;
        assertThatThrownBy(() -> service.nextRound(complete)).isInstanceOf(TournamentException.class);

        Tournament done = service.finish(complete);
        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(total);

        for (Standing standing : Standings.of(done)) {
            assertThat(standing.played()).as("player %s", standing.player().name()).isEqualTo(4);
            assertThat(standing.rested()).as("player %s", standing.player().name()).isEqualTo(1);
        }
    }

    private static void playFullMexicano(Scoring scoring) {
        TournamentService service = service();
        Tournament t = service.start(Mode.MEXICANO, scoring, 1, names(6));

        for (int round = 1; round <= 4; round++) {
            if (round > 1) {
                t = service.nextRound(t);
            }
            Round current = current(t);
            assertThat(current.number()).isEqualTo(round);
            assertThat(current.matches()).hasSize(1);
            assertThat(current.resting()).hasSize(2);
            int variant = 0;
            for (Match match : current.matches()) {
                t = service.recordScore(t, round, match.court(), score(scoring, variant++));
            }
            assertThat(service.canAdvance(t)).as("after round %d", round).isTrue();
        }

        t = service.nextRound(t);
        assertThat(t.rounds()).hasSize(5);
        assertThat(current(t).isComplete()).isFalse();

        Tournament done = service.finish(t);
        assertThat(done.finished()).isTrue();
        assertThat(done.rounds()).hasSize(4);
        for (Round round : done.rounds()) {
            assertThat(round.isComplete()).isTrue();
        }
        assertThat(service.canAdvance(done)).isFalse();
        assertThatThrownBy(() -> service.nextRound(done)).isInstanceOf(TournamentException.class);
    }
}
