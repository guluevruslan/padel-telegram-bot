package padel.engine;

import org.junit.jupiter.api.Test;
import padel.domain.Player;
import padel.domain.Round;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RestPickerTest {
    private static final Player ANNA = new Player(0, "Анна");
    private static final Player BORIS = new Player(1, "Борис");
    private static final Player VERA = new Player(2, "Вера");
    private static final Player GLEB = new Player(3, "Глеб");
    private static final Player DARIA = new Player(4, "Дарья");
    private static final Player EGOR = new Player(5, "Егор");

    private final RestPicker picker = new RestPicker();

    private static List<Player> players(int n) {
        List<Player> players = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            players.add(new Player(i, "Игрок" + i));
        }
        return players;
    }

    private static Round restRound(int number, Player... resting) {
        return new Round(number, List.of(), List.of(resting));
    }

    @Test
    void countZeroReturnsEmptyList() {
        List<Player> all = List.of(ANNA, BORIS, VERA, GLEB, DARIA);
        List<Round> history = List.of(restRound(1, ANNA), restRound(2, BORIS));

        assertThat(picker.pick(all, history, 0, new Random(1))).isEmpty();
    }

    @Test
    void returnsExactlyCountDifferentPlayers() {
        List<Player> all = List.of(ANNA, BORIS, VERA, GLEB, DARIA);
        List<Round> history = List.of(restRound(1, ANNA), restRound(2, BORIS, VERA));

        for (int count = 1; count <= all.size(); count++) {
            List<Player> resting = picker.pick(all, history, count, new Random(7));
            assertThat(resting).hasSize(count);
            assertThat(new HashSet<>(resting)).hasSize(count);
            assertThat(all).containsAll(resting);
        }
    }

    @Test
    void prefersPlayersWhoRestedLess() {
        List<Player> all = List.of(ANNA, BORIS, VERA, GLEB);
        List<Round> history = List.of(restRound(1, ANNA), restRound(2, ANNA), restRound(3, BORIS));

        for (int seed = 0; seed < 10; seed++) {
            assertThat(picker.pick(all, history, 2, new Random(seed)))
                    .as("seed=%d", seed)
                    .containsExactlyInAnyOrder(VERA, GLEB);
            assertThat(picker.pick(all, history, 3, new Random(seed)))
                    .as("seed=%d", seed)
                    .containsExactlyInAnyOrder(VERA, GLEB, BORIS);
        }
    }

    @Test
    void prefersPlayerWhoRestedLongerAgoOnEqualRests() {
        List<Player> all = List.of(ANNA, BORIS, VERA);
        List<Round> history = List.of(restRound(1, ANNA), restRound(2, BORIS), restRound(3, VERA));

        for (int seed = 0; seed < 10; seed++) {
            assertThat(picker.pick(all, history, 1, new Random(seed)))
                    .as("seed=%d", seed)
                    .containsExactly(ANNA);
            assertThat(picker.pick(all, history, 2, new Random(seed)))
                    .as("seed=%d", seed)
                    .containsExactly(ANNA, BORIS);
        }
    }

    @Test
    void restsStayBalancedOverThirtyRounds() {
        for (int n : new int[]{5, 6, 7, 9, 10, 11}) {
            int courts = n / 4;
            int count = n - 4 * courts;
            List<Player> all = players(n);
            List<Round> history = new ArrayList<>();
            Random random = new Random(n);
            int[] rested = new int[n];
            for (int number = 1; number <= 30; number++) {
                List<Player> resting = picker.pick(all, history, count, random);
                assertThat(resting).as("n=%d, round %d", n, number).hasSize(count);
                assertThat(new HashSet<>(resting)).as("n=%d, round %d", n, number).hasSize(count);
                for (Player player : resting) {
                    rested[player.id()]++;
                }
                history.add(new Round(number, List.of(), resting));
            }
            int min = rested[0];
            int max = rested[0];
            int total = 0;
            for (int value : rested) {
                min = Math.min(min, value);
                max = Math.max(max, value);
                total += value;
            }
            assertThat(max - min).as("n=%d", n).isLessThanOrEqualTo(1);
            assertThat(total).as("n=%d", n).isEqualTo(30 * count);
        }
    }

    @Test
    void sameSeedGivesSameResult() {
        List<Player> all = players(8);
        List<Round> history = new ArrayList<>();
        Random warmup = new Random(0);
        for (int number = 1; number <= 3; number++) {
            List<Player> resting = picker.pick(all, history, 3, warmup);
            history.add(new Round(number, List.of(), resting));
        }

        for (long seed : new long[]{0, 1, 2, 42, 2026}) {
            List<Player> first = picker.pick(all, history, 3, new Random(seed));
            List<Player> second = picker.pick(all, history, 3, new Random(seed));
            assertThat(second).as("seed=%d", seed).isEqualTo(first);
        }
    }

    @Test
    void differentSeedsGiveDifferentResultsWhenTied() {
        List<Player> all = players(5);
        Set<List<Player>> results = new HashSet<>();
        for (int seed = 0; seed < 50; seed++) {
            results.add(picker.pick(all, List.of(), 1, new Random(seed)));
        }
        assertThat(results).hasSizeGreaterThan(1);
    }

    @Test
    void rejectsCountOutOfPlayerRange() {
        List<Player> all = List.of(ANNA, BORIS, VERA, GLEB);

        assertThatThrownBy(() -> picker.pick(all, List.of(), -1, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> picker.pick(all, List.of(), 5, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsPlayerOfUnknownRound() {
        List<Player> all = List.of(ANNA, BORIS, VERA, GLEB);
        List<Round> history = List.of(restRound(1, DARIA));

        assertThatThrownBy(() -> picker.pick(all, history, 1, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicatePlayers() {
        List<Player> all = List.of(ANNA, BORIS, ANNA, VERA);

        assertThatThrownBy(() -> picker.pick(all, List.of(), 3, new Random(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
