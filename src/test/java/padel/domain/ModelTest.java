package padel.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModelTest {
    private static final Player ANNA = new Player(0, "Анна");
    private static final Player BORIS = new Player(1, "Борис");
    private static final Player VERA = new Player(2, "Вера");
    private static final Player GLEB = new Player(3, "Глеб");

    private static Scoring raceTo21() {
        return new Scoring(ScoringType.RACE_TO, 21);
    }

    private static List<Player> players() {
        return new ArrayList<>(List.of(ANNA, BORIS, VERA, GLEB));
    }

    private static Match match() {
        return new Match(1, new Pair(ANNA, BORIS), new Pair(VERA, GLEB), null);
    }

    @Test
    void playerTrimsName() {
        assertThat(new Player(0, "  Анна  ").name()).isEqualTo("Анна");
    }

    @Test
    void playerRejectsEmptyName() {
        assertThatThrownBy(() -> new Player(0, ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Player(0, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void playerRejectsNameLongerThanThirty() {
        assertThatThrownBy(() -> new Player(0, "x".repeat(31)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void playerAcceptsThirtyCharacters() {
        assertThat(new Player(0, "x".repeat(30)).name()).hasSize(30);
    }

    @Test
    void playerRejectsNegativeId() {
        assertThatThrownBy(() -> new Player(-1, "Анна"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pairRejectsSamePlayers() {
        assertThatThrownBy(() -> new Pair(ANNA, ANNA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pairAcceptsDifferentPlayers() {
        Pair pair = new Pair(ANNA, BORIS);
        assertThat(pair.a()).isEqualTo(ANNA);
        assertThat(pair.b()).isEqualTo(BORIS);
    }

    @Test
    void matchRejectsPlayerInBothPairs() {
        assertThatThrownBy(() -> new Match(1, new Pair(ANNA, BORIS), new Pair(ANNA, VERA), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Match(1, new Pair(ANNA, BORIS), new Pair(GLEB, BORIS), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Match(1, new Pair(ANNA, BORIS), new Pair(VERA, ANNA), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void matchRejectsCourtBelowOne() {
        assertThatThrownBy(() -> new Match(0, new Pair(ANNA, BORIS), new Pair(VERA, GLEB), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void matchStartsWithoutScoreAndWithScoreReturnsCopy() {
        Match match = match();
        assertThat(match.score()).isNull();

        Match scored = match.withScore(new Score(21, 15));
        assertThat(scored.score()).isEqualTo(new Score(21, 15));
        assertThat(scored.court()).isEqualTo(match.court());
        assertThat(scored.first()).isEqualTo(match.first());
        assertThat(scored.second()).isEqualTo(match.second());
        assertThat(match.score()).isNull();
    }

    @Test
    void roundIsCompleteWhenAllScoresEntered() {
        Round round = new Round(1, List.of(match().withScore(new Score(21, 15))), List.of());
        assertThat(round.isComplete()).isTrue();
    }

    @Test
    void roundIsIncompleteWhileAnyScoreIsMissing() {
        Round round = new Round(1, List.of(match().withScore(new Score(21, 15)), match()), List.of());
        assertThat(round.isComplete()).isFalse();

        assertThat(new Round(1, List.of(match()), List.of()).isComplete()).isFalse();
    }

    @Test
    void roundRejectsNumberBelowOne() {
        assertThatThrownBy(() -> new Round(0, List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void roundListsAreCopiedAndImmutable() {
        List<Match> matches = new ArrayList<>(List.of(match()));
        List<Player> resting = new ArrayList<>(List.of(ANNA));
        Round round = new Round(1, matches, resting);

        matches.add(match());
        resting.add(BORIS);

        assertThat(round.matches()).hasSize(1);
        assertThat(round.resting()).containsExactly(ANNA);

        assertThatThrownBy(() -> round.matches().add(match()))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> round.resting().add(BORIS))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void tournamentAcceptsFromFourToSixteenPlayers() {
        List<Player> four = players();
        assertThat(new Tournament(Mode.AMERICANO, raceTo21(), 1, four, List.of(), List.of(), false).players())
                .hasSize(4);

        List<Player> sixteen = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            sixteen.add(new Player(i, "Игрок " + i));
        }
        assertThat(new Tournament(Mode.MEXICANO, raceTo21(), 4, sixteen, List.of(), List.of(), false).players())
                .hasSize(16);
    }

    @Test
    void tournamentRejectsTooFewOrTooManyPlayers() {
        List<Player> three = new ArrayList<>(List.of(ANNA, BORIS, VERA));
        assertThatThrownBy(() -> new Tournament(Mode.AMERICANO, raceTo21(), 1, three, List.of(), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);

        List<Player> seventeen = new ArrayList<>();
        for (int i = 0; i < 17; i++) {
            seventeen.add(new Player(i, "Игрок " + i));
        }
        assertThatThrownBy(() -> new Tournament(Mode.AMERICANO, raceTo21(), 1, seventeen, List.of(), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tournamentRejectsDuplicateNamesIgnoringCaseIncludingCyrillic() {
        List<Player> duplicates = new ArrayList<>(
                List.of(new Player(0, "Иван"), new Player(1, "ИВАН"), VERA, GLEB));
        assertThatThrownBy(() -> new Tournament(Mode.AMERICANO, raceTo21(), 1, duplicates, List.of(), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);

        List<Player> duplicatesAfterTrim = new ArrayList<>(
                List.of(ANNA, BORIS, new Player(2, "  анна "), GLEB));
        assertThatThrownBy(() -> new Tournament(Mode.AMERICANO, raceTo21(), 1, duplicatesAfterTrim, List.of(), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tournamentRejectsCourtsOutsideOneToFour() {
        assertThatThrownBy(() -> new Tournament(Mode.AMERICANO, raceTo21(), 0, players(), List.of(), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Tournament(Mode.AMERICANO, raceTo21(), 5, players(), List.of(), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tournamentRejectsScheduleInMexicano() {
        Round round = new Round(1, List.of(match()), List.of());
        assertThatThrownBy(() -> new Tournament(Mode.MEXICANO, raceTo21(), 1, players(), List.of(round), List.of(), false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tournamentListsAreCopiedAndImmutable() {
        List<Player> players = players();
        List<Round> schedule = new ArrayList<>();
        List<Round> rounds = new ArrayList<>();
        Tournament tournament =
                new Tournament(Mode.AMERICANO, raceTo21(), 1, players, schedule, rounds, false);

        players.add(new Player(4, "Дарья"));
        Round round = new Round(1, List.of(match()), List.of());
        schedule.add(round);
        rounds.add(round);

        assertThat(tournament.players()).hasSize(4);
        assertThat(tournament.schedule()).isEmpty();
        assertThat(tournament.rounds()).isEmpty();

        assertThatThrownBy(() -> tournament.players().add(new Player(4, "Дарья")))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> tournament.schedule().add(new Round(1, List.of(), List.of())))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> tournament.rounds().add(new Round(1, List.of(), List.of())))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void scoreHoldsBothPairPoints() {
        Score score = new Score(11, 10);
        assertThat(score.first()).isEqualTo(11);
        assertThat(score.second()).isEqualTo(10);
    }
}
