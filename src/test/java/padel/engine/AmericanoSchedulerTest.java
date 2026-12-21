package padel.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import padel.domain.Match;
import padel.domain.Player;
import padel.domain.Round;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AmericanoSchedulerTest {
    private static List<Player> players(int n) {
        List<Player> players = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            players.add(new Player(i, "Игрок " + i));
        }
        return players;
    }

    private static long key(int a, int b) {
        return Math.min(a, b) * 32L + Math.max(a, b);
    }

    static Stream<Arguments> variants() {
        return IntStream.rangeClosed(4, 16).boxed()
                .flatMap(n -> IntStream.rangeClosed(1, 4).mapToObj(courts -> Arguments.of(n, courts)));
    }

    @ParameterizedTest
    @CsvSource({
            "4, 1, 3",
            "5, 1, 5",
            "6, 1, 9",
            "7, 1, 14",
            "8, 1, 14",
            "8, 2, 7",
            "9, 2, 9",
            "10, 2, 15",
            "11, 2, 22",
            "12, 3, 11",
            "16, 4, 15"
    })
    void roundCountMatchesTable(int players, int courts, int expected) {
        assertThat(AmericanoScheduler.roundCount(players, courts)).isEqualTo(expected);
    }

    @ParameterizedTest
    @MethodSource("variants")
    void scheduleMeetsInvariants(int n, int courts) {
        List<Player> players = players(n);
        int c = Math.min(courts, n / 4);
        List<Round> schedule = AmericanoScheduler.schedule(players, courts, new Random(2026));

        assertThat(schedule).hasSize(AmericanoScheduler.roundCount(n, courts));

        Map<Long, Integer> partnerMeetings = new HashMap<>();
        int[] matchesPlayed = new int[n];

        for (int i = 0; i < schedule.size(); i++) {
            Round round = schedule.get(i);
            assertThat(round.number()).isEqualTo(i + 1);
            assertThat(round.matches()).hasSize(c);

            Set<Integer> usedCourts = new HashSet<>();
            Set<Integer> playing = new HashSet<>();
            for (Match match : round.matches()) {
                assertThat(match.court()).isBetween(1, c);
                assertThat(usedCourts.add(match.court())).isTrue();
                assertThat(match.score()).isNull();

                int a = match.first().a().id();
                int b = match.first().b().id();
                int x = match.second().a().id();
                int y = match.second().b().id();
                assertThat(playing.add(a)).as("player %d twice in round %d", a, i + 1).isTrue();
                assertThat(playing.add(b)).as("player %d twice in round %d", b, i + 1).isTrue();
                assertThat(playing.add(x)).as("player %d twice in round %d", x, i + 1).isTrue();
                assertThat(playing.add(y)).as("player %d twice in round %d", y, i + 1).isTrue();

                matchesPlayed[a]++;
                matchesPlayed[b]++;
                matchesPlayed[x]++;
                matchesPlayed[y]++;
                partnerMeetings.merge(key(a, b), 1, Integer::sum);
                partnerMeetings.merge(key(x, y), 1, Integer::sum);
            }
            assertThat(playing).hasSize(4 * c);

            assertThat(round.resting()).hasSize(n - 4 * c);
            Set<Integer> resting = new HashSet<>();
            for (Player player : round.resting()) {
                assertThat(resting.add(player.id())).isTrue();
            }
            for (Player player : players) {
                assertThat(playing.contains(player.id()) ^ resting.contains(player.id()))
                        .as("player %d in round %d", player.id(), i + 1)
                        .isTrue();
            }
        }

        for (int i = 0; i < n; i++) {
            assertThat(matchesPlayed[i]).isEqualTo(matchesPlayed[0]);
            for (int j = i + 1; j < n; j++) {
                assertThat(partnerMeetings.getOrDefault(key(i, j), 0))
                        .as("partners %d-%d", i, j)
                        .isGreaterThanOrEqualTo(1);
            }
        }

        if (n == 4 * c || n == 4 * c + 1) {
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    assertThat(partnerMeetings.getOrDefault(key(i, j), 0))
                            .as("partners %d-%d", i, j)
                            .isEqualTo(1);
                }
            }
        }
    }

    @Test
    void sameSeedGivesSameSchedule() {
        List<Player> players = players(9);
        List<Round> first = AmericanoScheduler.schedule(players, 2, new Random(42));
        List<Round> second = AmericanoScheduler.schedule(players, 2, new Random(42));
        assertThat(second).isEqualTo(first);
    }

    @Test
    void scheduleDoesNotChangeInputList() {
        List<Player> players = players(8);
        List<Player> before = List.copyOf(players);
        AmericanoScheduler.schedule(players, 2, new Random(7));
        assertThat(players).isEqualTo(before);
    }

    @Test
    void allVariantsTogetherAreComputedUnderFiveSeconds() {
        long start = System.nanoTime();
        for (int n = 4; n <= 16; n++) {
            for (int courts = 1; courts <= 4; courts++) {
                AmericanoScheduler.schedule(players(n), courts, new Random(7));
            }
        }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
        assertThat(elapsedMillis).isLessThan(5000);
    }

    @Test
    void rejectsPlayersOutsideFourToSixteen() {
        assertThatThrownBy(() -> AmericanoScheduler.roundCount(3, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmericanoScheduler.roundCount(17, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmericanoScheduler.schedule(players(3), 1, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmericanoScheduler.schedule(players(17), 1, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsCourtsOutsideOneToFour() {
        assertThatThrownBy(() -> AmericanoScheduler.roundCount(8, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmericanoScheduler.roundCount(8, 5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmericanoScheduler.schedule(players(8), 0, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmericanoScheduler.schedule(players(8), 5, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> AmericanoScheduler.schedule(null, 1, new Random(1)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AmericanoScheduler.schedule(players(8), 1, null))
                .isInstanceOf(NullPointerException.class);
    }
}
