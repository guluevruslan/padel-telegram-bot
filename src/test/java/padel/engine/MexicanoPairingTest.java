package padel.engine;

import org.junit.jupiter.api.Test;
import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.Scoring;
import padel.domain.ScoringType;
import padel.domain.Tournament;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MexicanoPairingTest {
    private final MexicanoPairing pairing = new MexicanoPairing();

    private static List<Player> players(int n) {
        List<Player> players = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            players.add(new Player(i, "Игрок" + i));
        }
        return players;
    }

    private static Scoring raceTo21() {
        return new Scoring(ScoringType.RACE_TO, 21);
    }

    private static Tournament tournament(int courts, List<Player> players, Round... rounds) {
        return new Tournament(Mode.MEXICANO, raceTo21(), courts, players, List.of(), List.of(rounds), false);
    }

    private static Match match(int court, Pair first, Pair second, Score score) {
        return new Match(court, first, second, score);
    }

    private static List<Player> quadOf(Match match) {
        return List.of(match.first().a(), match.second().a(), match.second().b(), match.first().b());
    }

    private static List<Player> playingOf(Round round) {
        List<Player> playing = new ArrayList<>();
        for (Match match : round.matches()) {
            playing.addAll(quadOf(match));
        }
        return playing;
    }

    private static List<Player> playersOf(Round round) {
        List<Player> all = new ArrayList<>(playingOf(round));
        all.addAll(round.resting());
        return all;
    }

    @Test
    void firstRoundIsReproducibleBySeed() {
        for (int n : new int[]{8, 9, 10}) {
            List<Player> players = players(n);
            for (long seed : new long[]{0, 1, 2, 42, 2026}) {
                Tournament t = tournament(2, players);
                Round first = pairing.nextRound(t, new Random(seed));
                Round again = pairing.nextRound(t, new Random(seed));
                assertThat(again).as("n=%d, seed=%d", n, seed).isEqualTo(first);
            }
        }
    }

    @Test
    void firstRoundIsShuffledByRandom() {
        List<Player> players = players(8);
        Set<List<Player>> orders = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) {
            Round round = pairing.nextRound(tournament(2, players), new Random(seed));
            assertThat(round.resting()).as("seed=%d", seed).isEmpty();
            assertThat(round.matches()).as("seed=%d", seed).hasSize(2);
            orders.add(playingOf(round));
        }
        assertThat(orders).hasSizeGreaterThan(1);
    }

    @Test
    void secondRoundGoesByTableWithOnePlusFourAgainstTwoPlusThree() {
        List<Player> players = players(8);
        Player p0 = players.get(0);
        Player p1 = players.get(1);
        Player p2 = players.get(2);
        Player p3 = players.get(3);
        Player p4 = players.get(4);
        Player p5 = players.get(5);
        Player p6 = players.get(6);
        Player p7 = players.get(7);
        Round first = new Round(1, List.of(
                match(1, new Pair(p0, p1), new Pair(p2, p3), new Score(21, 10)),
                match(2, new Pair(p4, p5), new Pair(p6, p7), new Score(21, 5))),
                List.of());
        Tournament t = tournament(2, players, first);

        Round expected = new Round(2, List.of(
                match(1, new Pair(p4, p1), new Pair(p5, p0), null),
                match(2, new Pair(p2, p7), new Pair(p3, p6), null)),
                List.of());
        assertThat(pairing.nextRound(t, new Random(3))).isEqualTo(expected);
        assertThat(pairing.nextRound(t, new Random(4))).isEqualTo(expected);
    }

    @Test
    void laterRoundsGoByTableNotByInputOrder() {
        List<Player> players = players(6);
        Player p0 = players.get(0);
        Player p1 = players.get(1);
        Player p2 = players.get(2);
        Player p3 = players.get(3);
        Player p4 = players.get(4);
        Player p5 = players.get(5);
        Round first = new Round(1, List.of(
                match(1, new Pair(p0, p1), new Pair(p4, p5), new Score(21, 20))),
                List.of(p2, p3));
        Round second = new Round(2, List.of(
                match(1, new Pair(p0, p1), new Pair(p2, p3), new Score(21, 0))),
                List.of(p4, p5));
        Tournament t = tournament(1, players, first, second);

        for (long seed = 0; seed < 20; seed++) {
            Round third = pairing.nextRound(t, new Random(seed));
            assertThat(third.number()).as("seed=%d", seed).isEqualTo(3);
            assertThat(third.resting()).as("seed=%d", seed).containsExactlyInAnyOrder(p0, p1);
            assertThat(third.matches()).as("seed=%d", seed).containsExactly(
                    match(1, new Pair(p4, p3), new Pair(p5, p2), null));
        }
    }

    @Test
    void oneUnplayedPlayerSitsAfterHalfOfThePlayedInSecondRound() {
        List<Player> players = players(5);
        Player p0 = players.get(0);
        Player p1 = players.get(1);
        Player p2 = players.get(2);
        Player p3 = players.get(3);
        Player p4 = players.get(4);
        Round first = new Round(1, List.of(
                match(1, new Pair(p0, p1), new Pair(p2, p3), new Score(21, 10))),
                List.of(p4));
        Tournament t = tournament(1, players, first);

        for (long seed = 0; seed < 20; seed++) {
            Round second = pairing.nextRound(t, new Random(seed));
            List<Player> playing = playingOf(second);
            assertThat(playing).as("seed=%d", seed).hasSize(4);
            assertThat(playing.get(1)).as("seed=%d", seed).isEqualTo(p4);
            assertThat(second.resting()).as("seed=%d", seed).doesNotContain(p4);
            assertThat(playedOrder(playing, p4))
                    .as("seed=%d", seed)
                    .containsExactlyElementsOf(tableOrder(List.of(p0, p1, p2, p3), second));
        }
    }

    @Test
    void severalUnplayedPlayersStandTogetherInTheMiddle() {
        List<Player> players = players(12);
        Player p0 = players.get(0);
        Player p1 = players.get(1);
        Player p2 = players.get(2);
        Player p3 = players.get(3);
        Player p4 = players.get(4);
        Player p5 = players.get(5);
        Player p6 = players.get(6);
        Player p7 = players.get(7);
        Player p8 = players.get(8);
        Player p9 = players.get(9);
        Player p10 = players.get(10);
        Player p11 = players.get(11);
        Round first = new Round(1, List.of(
                match(1, new Pair(p0, p1), new Pair(p2, p3), new Score(21, 10)),
                match(2, new Pair(p4, p5), new Pair(p6, p7), new Score(21, 10))),
                List.of(p8, p9, p10, p11));
        Tournament t = tournament(2, players, first);
        List<Player> played = List.of(p0, p1, p4, p5, p2, p3, p6, p7);

        for (long seed = 0; seed < 20; seed++) {
            Round second = pairing.nextRound(t, new Random(seed));
            List<Player> playing = playingOf(second);
            assertThat(playing).as("seed=%d", seed).hasSize(8);
            assertThat(playing.subList(2, 6)).as("seed=%d", seed).containsExactly(p8, p9, p10, p11);
            assertThat(playedOrder(playing, p8, p9, p10, p11))
                    .as("seed=%d", seed)
                    .containsExactlyElementsOf(tableOrder(played, second));
        }
    }

    private static List<Player> playedOrder(List<Player> playing, Player... unplayed) {
        List<Player> rest = new ArrayList<>(playing);
        for (Player player : unplayed) {
            assertThat(rest.remove(player)).isTrue();
        }
        return rest;
    }

    private static List<Player> tableOrder(List<Player> played, Round round) {
        List<Player> expected = new ArrayList<>(played);
        expected.removeAll(round.resting());
        return expected;
    }

    @Test
    void restingAreExcludedBeforeQuadsWhenNotMultipleOfFour() {
        List<Player> players = players(9);
        Round round = pairing.nextRound(tournament(2, players), new Random(11));

        assertThat(round.matches()).hasSize(2);
        assertThat(round.resting()).hasSize(1);
        Player resting = round.resting().get(0);
        assertThat(playingOf(round)).hasSize(8).doesNotContain(resting);
        assertThat(playersOf(round)).containsExactlyInAnyOrderElementsOf(players);
        for (Match match : round.matches()) {
            assertThat(quadOf(match)).hasSize(4);
        }
    }

    @Test
    void occupiedCourtsAreMinOfCourtsAndPlayersOverFour() {
        int[][] cases = {
                {4, 1, 1}, {4, 4, 1}, {5, 4, 1}, {6, 2, 1}, {7, 1, 1},
                {8, 1, 1}, {8, 2, 2}, {8, 4, 2}, {9, 2, 2}, {9, 4, 2},
                {10, 3, 2}, {11, 4, 2}, {12, 2, 2}, {12, 3, 3}, {12, 4, 3},
                {13, 4, 3}, {14, 3, 3}, {15, 4, 3}, {16, 3, 3}, {16, 4, 4},
        };
        for (int[] c : cases) {
            int n = c[0];
            int courts = c[1];
            int occupied = c[2];
            Round round = pairing.nextRound(tournament(courts, players(n)), new Random(5));

            assertThat(round.matches()).as("n=%d, courts=%d", n, courts).hasSize(occupied);
            assertThat(round.resting()).as("n=%d, courts=%d", n, courts).hasSize(n - 4 * occupied);
            for (int i = 0; i < occupied; i++) {
                assertThat(round.matches().get(i).court())
                        .as("n=%d, courts=%d, match %d", n, courts, i)
                        .isEqualTo(i + 1);
            }
            assertThat(playersOf(round)).as("n=%d, courts=%d", n, courts)
                    .containsExactlyInAnyOrderElementsOf(players(n));
        }
    }

    @Test
    void roundNumberIsOneMoreThanPrevious() {
        List<Player> players = players(8);
        Tournament t = tournament(2, players);

        Round first = pairing.nextRound(t, new Random(1));
        assertThat(first.number()).isEqualTo(1);

        Round second = pairing.nextRound(tournament(2, players, first), new Random(1));
        assertThat(second.number()).isEqualTo(2);

        Round third = pairing.nextRound(tournament(2, players, first, second), new Random(1));
        assertThat(third.number()).isEqualTo(3);
    }

    @Test
    void rejectsNullArguments() {
        Tournament t = tournament(2, players(8));

        assertThatThrownBy(() -> pairing.nextRound(null, new Random(1)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> pairing.nextRound(t, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsAmericanoTournament() {
        List<Player> players = players(8);
        Tournament t = new Tournament(Mode.AMERICANO, raceTo21(), 2, players, List.of(), List.of(), false);

        assertThatThrownBy(() -> pairing.nextRound(t, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
