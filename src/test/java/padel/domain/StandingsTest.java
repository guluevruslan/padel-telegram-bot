package padel.domain;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class StandingsTest {
    private static final Player ANNA = new Player(0, "Анна");
    private static final Player BORIS = new Player(1, "Борис");
    private static final Player VERA = new Player(2, "Вера");
    private static final Player GLEB = new Player(3, "Глеб");
    private static final Player DARIA = new Player(4, "Дарья");
    private static final Player EGOR = new Player(5, "Егор");

    private static Scoring raceTo21() {
        return new Scoring(ScoringType.RACE_TO, 21);
    }

    private static Match match(Pair first, Pair second, Score score) {
        return new Match(1, first, second, score);
    }

    private static Tournament tournament(Mode mode, Scoring scoring, List<Player> players, Round... rounds) {
        return new Tournament(mode, scoring, 1, players, List.of(), List.of(rounds), false);
    }

    private static Standing standing(List<Standing> standings, Player player) {
        return standings.stream()
                .filter(s -> s.player().equals(player))
                .findFirst()
                .orElseThrow();
    }

    private static List<Player> players(String... names) {
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            players.add(new Player(i, names[i]));
        }
        return players;
    }

    @Test
    void pairPointsGoToEachPlayerAndWinCountsForBoth() {
        Round round = new Round(1,
                List.of(match(new Pair(ANNA, BORIS), new Pair(VERA, GLEB), new Score(21, 15))),
                List.of());
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), List.of(ANNA, BORIS, VERA, GLEB), round));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 21, 1, 6, 1, 0));
        assertThat(standing(standings, BORIS)).isEqualTo(new Standing(BORIS, 21, 1, 6, 1, 0));
        assertThat(standing(standings, VERA)).isEqualTo(new Standing(VERA, 15, 0, -6, 1, 0));
        assertThat(standing(standings, GLEB)).isEqualTo(new Standing(GLEB, 15, 0, -6, 1, 0));
    }

    @Test
    void mexicanoRestAwardsNoPointsButCountsRounds() {
        Round round = new Round(1,
                List.of(match(new Pair(BORIS, VERA), new Pair(GLEB, DARIA), new Score(21, 0))),
                List.of(ANNA));
        List<Standing> standings = Standings.of(
                tournament(Mode.MEXICANO, raceTo21(), List.of(ANNA, BORIS, VERA, GLEB, DARIA), round));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 0, 0, 0, 0, 1));
        assertThat(standing(standings, BORIS)).isEqualTo(new Standing(BORIS, 21, 1, 21, 1, 0));
    }

    @Test
    void americanoRestAwardsZeroPoints() {
        Round round = new Round(1,
                List.of(match(new Pair(BORIS, VERA), new Pair(GLEB, DARIA), new Score(21, 0))),
                List.of(ANNA));
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), List.of(ANNA, BORIS, VERA, GLEB, DARIA), round));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 0, 0, 0, 0, 1));
    }

    @Test
    void restDoesNotChangeWinsDiffAndPlayed() {
        Round first = new Round(1,
                List.of(match(new Pair(BORIS, VERA), new Pair(GLEB, DARIA), new Score(21, 5))),
                List.of(ANNA));
        Round second = new Round(2,
                List.of(match(new Pair(ANNA, BORIS), new Pair(GLEB, DARIA), new Score(10, 21))),
                List.of(VERA));
        List<Standing> standings = Standings.of(
                tournament(Mode.MEXICANO, raceTo21(), List.of(ANNA, BORIS, VERA, GLEB, DARIA), first, second));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 10, 0, -11, 1, 1));
        assertThat(standing(standings, VERA)).isEqualTo(new Standing(VERA, 21, 1, 16, 1, 1));
    }

    @Test
    void incompleteRoundAffectsNeitherPointsNorRest() {
        List<Player> players = players("И0", "И1", "И2", "И3", "И4", "И5", "И6", "И7", "И8");
        Player p0 = players.get(0);
        Player p1 = players.get(1);
        Player p2 = players.get(2);
        Player p3 = players.get(3);
        Player p4 = players.get(4);
        Player p5 = players.get(5);
        Player p6 = players.get(6);
        Player p7 = players.get(7);
        Player p8 = players.get(8);

        Round complete = new Round(1,
                List.of(match(new Pair(p0, p1), new Pair(p2, p3), new Score(21, 5))),
                List.of(p8));
        Round incomplete = new Round(2,
                List.of(
                        match(new Pair(p0, p1), new Pair(p2, p3), new Score(21, 0)),
                        match(new Pair(p4, p5), new Pair(p6, p7), null)),
                List.of(p8));
        List<Standing> standings = Standings.of(
                tournament(Mode.MEXICANO, raceTo21(), players, complete, incomplete));

        assertThat(standing(standings, p0)).isEqualTo(new Standing(p0, 21, 1, 16, 1, 0));
        assertThat(standing(standings, p2)).isEqualTo(new Standing(p2, 5, 0, -16, 1, 0));
        assertThat(standing(standings, p4)).isEqualTo(new Standing(p4, 0, 0, 0, 0, 0));
        assertThat(standing(standings, p7)).isEqualTo(new Standing(p7, 0, 0, 0, 0, 0));
        assertThat(standing(standings, p8)).isEqualTo(new Standing(p8, 0, 0, 0, 0, 1));
    }

    @Test
    void beforeFirstCompletedRoundAllZeroAndInputOrderPreserved() {
        List<Player> players = players("Ян", "Алина", "Марк", "Борис");
        Round incomplete = new Round(1,
                List.of(match(new Pair(players.get(0), players.get(1)),
                        new Pair(players.get(2), players.get(3)), null)),
                List.of());
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), players, incomplete));

        assertThat(standings).hasSize(4);
        assertThat(standings).allSatisfy(s -> {
            assertThat(s.points()).isZero();
            assertThat(s.wins()).isZero();
            assertThat(s.diff()).isZero();
            assertThat(s.played()).isZero();
            assertThat(s.rested()).isZero();
        });
        assertThat(standings).extracting(Standing::player)
                .containsExactly(players.get(0), players.get(1), players.get(2), players.get(3));
    }

    @Test
    void sortsByPointsBeforeWinsAndDiff() {
        Round first = new Round(1,
                List.of(match(new Pair(ANNA, VERA), new Pair(GLEB, DARIA), new Score(20, 21))),
                List.of(BORIS));
        Round second = new Round(2,
                List.of(match(new Pair(ANNA, GLEB), new Pair(BORIS, DARIA), new Score(20, 21))),
                List.of(VERA));
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), List.of(ANNA, BORIS, VERA, GLEB, DARIA), first, second));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 40, 0, -2, 2, 0));
        assertThat(standing(standings, BORIS)).isEqualTo(new Standing(BORIS, 21, 1, 1, 1, 1));
        assertThat(standings).extracting(Standing::player)
                .containsExactly(DARIA, GLEB, ANNA, BORIS, VERA);
    }

    @Test
    void sortsByWinsOnEqualPoints() {
        Round first = new Round(1,
                List.of(match(new Pair(ANNA, VERA), new Pair(GLEB, DARIA), new Score(21, 0))),
                List.of(BORIS, EGOR));
        Round second = new Round(2,
                List.of(match(new Pair(BORIS, VERA), new Pair(GLEB, DARIA), new Score(10, 21))),
                List.of(ANNA, EGOR));
        Round third = new Round(3,
                List.of(match(new Pair(BORIS, VERA), new Pair(GLEB, DARIA), new Score(11, 21))),
                List.of(ANNA, EGOR));
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), List.of(ANNA, BORIS, VERA, GLEB, DARIA, EGOR),
                        first, second, third));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 21, 1, 21, 1, 2));
        assertThat(standing(standings, BORIS)).isEqualTo(new Standing(BORIS, 21, 0, -21, 2, 1));
        assertThat(standings).extracting(Standing::player)
                .containsExactly(GLEB, DARIA, VERA, ANNA, BORIS, EGOR);
    }

    @Test
    void sortsByDiffOnEqualPointsAndWins() {
        Round first = new Round(1,
                List.of(match(new Pair(ANNA, VERA), new Pair(GLEB, DARIA), new Score(21, 0))),
                List.of(BORIS, EGOR));
        Round second = new Round(2,
                List.of(match(new Pair(BORIS, VERA), new Pair(GLEB, DARIA), new Score(21, 20))),
                List.of(ANNA, EGOR));
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), List.of(BORIS, ANNA, VERA, GLEB, DARIA, EGOR),
                        first, second));

        assertThat(standing(standings, ANNA)).isEqualTo(new Standing(ANNA, 21, 1, 21, 1, 1));
        assertThat(standing(standings, BORIS)).isEqualTo(new Standing(BORIS, 21, 1, 1, 1, 1));
        assertThat(standings).extracting(Standing::player)
                .containsExactly(VERA, ANNA, BORIS, GLEB, DARIA, EGOR);
    }

    @Test
    void sortsByInputOrderOnFullTie() {
        List<Player> players = players("Ян", "Алина", "Марк", "Борис");
        Round round = new Round(1,
                List.of(match(new Pair(players.get(0), players.get(1)),
                        new Pair(players.get(2), players.get(3)), new Score(21, 15))),
                List.of());
        List<Standing> standings = Standings.of(
                tournament(Mode.AMERICANO, raceTo21(), players, round));

        assertThat(standing(standings, players.get(0))).isEqualTo(new Standing(players.get(0), 21, 1, 6, 1, 0));
        assertThat(standing(standings, players.get(1))).isEqualTo(new Standing(players.get(1), 21, 1, 6, 1, 0));
        assertThat(standing(standings, players.get(2))).isEqualTo(new Standing(players.get(2), 15, 0, -6, 1, 0));
        assertThat(standing(standings, players.get(3))).isEqualTo(new Standing(players.get(3), 15, 0, -6, 1, 0));
        assertThat(standings).extracting(Standing::player)
                .containsExactly(players.get(0), players.get(1), players.get(2), players.get(3));
    }

    @Test
    void averageTextIsOneDecimalWithCommaAndDashWithoutMatches() {
        assertThat(new Standing(ANNA, 56, 4, 0, 4, 0).averageText(',')).isEqualTo("14,0");
        assertThat(new Standing(ANNA, 53, 2, 0, 4, 0).averageText(',')).isEqualTo("13,3");
        assertThat(new Standing(ANNA, 38, 1, 0, 4, 0).averageText(',')).isEqualTo("9,5");
        assertThat(new Standing(ANNA, 40, 1, 0, 3, 0).averageText(',')).isEqualTo("13,3");
        assertThat(new Standing(ANNA, 0, 0, 0, 0, 0).averageText(',')).isEqualTo("—");
        assertThat(new Standing(ANNA, 53, 2, 0, 4, 0).averageText('.')).isEqualTo("13.3");
    }

    @Test
    void averageTextDoesNotDependOnDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertThat(new Standing(ANNA, 56, 4, 0, 4, 0).averageText(',')).isEqualTo("14,0");
            Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
            assertThat(new Standing(ANNA, 53, 2, 0, 4, 0).averageText(',')).isEqualTo("13,3");
            assertThat(new Standing(ANNA, 0, 0, 0, 0, 0).averageText(',')).isEqualTo("—");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void mexicanoSortsByAverageNotByTotalPoints() {
        List<Player> players = players("Аня", "Боря", "Витя", "Галя", "Дима", "Ева");
        Player a = players.get(0);
        Player b = players.get(1);
        Player c = players.get(2);
        Player d = players.get(3);
        Player e = players.get(4);
        Player f = players.get(5);
        Round first = new Round(1,
                List.of(match(new Pair(a, b), new Pair(c, d), new Score(7, 21))),
                List.of(e, f));
        Round second = new Round(2,
                List.of(match(new Pair(a, b), new Pair(c, d), new Score(7, 21))),
                List.of(e, f));
        Round third = new Round(3,
                List.of(match(new Pair(a, c), new Pair(b, d), new Score(21, 15))),
                List.of(e, f));
        Round fourth = new Round(4,
                List.of(match(new Pair(a, d), new Pair(b, c), new Score(21, 15))),
                List.of(e, f));
        Round fifth = new Round(5,
                List.of(match(new Pair(b, c), new Pair(d, e), new Score(21, 5))),
                List.of(a, f));
        List<Standing> standings = Standings.of(tournament(
                Mode.MEXICANO, raceTo21(), players, first, second, third, fourth, fifth));

        assertThat(standing(standings, a)).isEqualTo(new Standing(a, 56, 2, -16, 4, 1));
        assertThat(standing(standings, b)).isEqualTo(new Standing(b, 65, 1, -24, 5, 0));
        assertThat(standing(standings, a).averageText(',')).isEqualTo("14,0");
        assertThat(standing(standings, b).averageText(',')).isEqualTo("13,0");
        assertThat(standings).extracting(Standing::player)
                .containsExactly(c, d, a, b, e, f);
    }

    @Test
    void mexicanoSortsByWinsPerMatchOnEqualAverage() {
        List<Player> players = players("Аня", "Боря", "Витя", "Галя", "Дима", "Ева");
        Player a = players.get(0);
        Player b = players.get(1);
        Player c = players.get(2);
        Player d = players.get(3);
        Player e = players.get(4);
        Player f = players.get(5);
        Round first = new Round(1,
                List.of(match(new Pair(a, c), new Pair(d, e), new Score(21, 0))),
                List.of(b, f));
        Round second = new Round(2,
                List.of(match(new Pair(a, d), new Pair(e, f), new Score(1, 21))),
                List.of(b, c));
        Round third = new Round(3,
                List.of(match(new Pair(b, c), new Pair(d, e), new Score(21, 6))),
                List.of(a, f));
        Round fourth = new Round(4,
                List.of(match(new Pair(b, e), new Pair(f, c), new Score(6, 21))),
                List.of(a, d));
        Round fifth = new Round(5,
                List.of(match(new Pair(b, f), new Pair(c, d), new Score(6, 21))),
                List.of(a, e));
        List<Standing> standings = Standings.of(tournament(
                Mode.MEXICANO, raceTo21(), players, first, second, third, fourth, fifth));

        assertThat(standing(standings, a).averageText(',')).isEqualTo("11,0");
        assertThat(standing(standings, b).averageText(',')).isEqualTo("11,0");
        assertThat(standings).extracting(Standing::player)
                .containsExactly(c, f, a, b, e, d);
    }

    @Test
    void mexicanoSortsByDiffPerMatchOnEqualAverageAndWins() {
        List<Player> players = players("Аня", "Боря", "Витя", "Галя", "Дима", "Ева");
        Player a = players.get(0);
        Player b = players.get(1);
        Player c = players.get(2);
        Player d = players.get(3);
        Player e = players.get(4);
        Player f = players.get(5);
        Round first = new Round(1,
                List.of(match(new Pair(a, c), new Pair(d, e), new Score(21, 0))),
                List.of(b, f));
        Round second = new Round(2,
                List.of(match(new Pair(b, c), new Pair(d, e), new Score(21, 1))),
                List.of(a, f));
        Round third = new Round(3,
                List.of(match(new Pair(b, e), new Pair(f, c), new Score(21, 0))),
                List.of(a, d));
        List<Standing> standings = Standings.of(
                tournament(Mode.MEXICANO, raceTo21(), players, first, second, third));

        assertThat(standing(standings, a).averageText(',')).isEqualTo("21,0");
        assertThat(standing(standings, b).averageText(',')).isEqualTo("21,0");
        assertThat(standings).extracting(Standing::player)
                .containsExactly(a, b, c, e, d, f);
    }

    @Test
    void mexicanoSortsByInputOrderOnFullTie() {
        List<Player> players = players("Ян", "Алина", "Марк", "Борис");
        Round round = new Round(1,
                List.of(match(new Pair(players.get(0), players.get(1)),
                        new Pair(players.get(2), players.get(3)), new Score(21, 15))),
                List.of());
        List<Standing> standings = Standings.of(
                tournament(Mode.MEXICANO, raceTo21(), players, round));

        assertThat(standings).extracting(Standing::player)
                .containsExactly(players.get(0), players.get(1), players.get(2), players.get(3));
    }

    @Test
    void mexicanoComparesCloseAveragesExactly() {
        List<Player> players = players("Аня", "Боря", "Витя", "Галя", "Дима", "Ева");
        Player a = players.get(0);
        Player b = players.get(1);
        Player c = players.get(2);
        Player d = players.get(3);
        Player e = players.get(4);
        Player f = players.get(5);
        Round first = new Round(1,
                List.of(match(new Pair(a, c), new Pair(d, e), new Score(21, 0))),
                List.of(b, f));
        Round second = new Round(2,
                List.of(match(new Pair(a, d), new Pair(e, f), new Score(19, 21))),
                List.of(b, c));
        Round third = new Round(3,
                List.of(match(new Pair(a, e), new Pair(f, c), new Score(0, 21))),
                List.of(b, d));
        Round fourth = new Round(4,
                List.of(match(new Pair(b, c), new Pair(d, e), new Score(21, 11))),
                List.of(a, f));
        Round fifth = new Round(5,
                List.of(match(new Pair(b, d), new Pair(e, f), new Score(21, 11))),
                List.of(a, c));
        Round sixth = new Round(6,
                List.of(match(new Pair(b, e), new Pair(f, c), new Score(11, 21))),
                List.of(a, d));
        Round seventh = new Round(7,
                List.of(match(new Pair(b, f), new Pair(c, d), new Score(0, 21))),
                List.of(a, e));
        List<Standing> standings = Standings.of(tournament(
                Mode.MEXICANO, raceTo21(), players, first, second, third, fourth, fifth, sixth, seventh));

        assertThat(standing(standings, a)).isEqualTo(new Standing(a, 40, 1, -2, 3, 4));
        assertThat(standing(standings, b)).isEqualTo(new Standing(b, 53, 2, -11, 4, 3));
        assertThat(standing(standings, a).averageText(',')).isEqualTo("13,3");
        assertThat(standing(standings, b).averageText(',')).isEqualTo("13,3");
        List<Player> order = standings.stream().map(Standing::player).toList();
        assertThat(order.indexOf(a)).as("40 for 3 ranks above 53 for 4").isLessThan(order.indexOf(b));
    }

    @Test
    void mexicanoPlayersWithoutMatchesGoLastInInputOrder() {
        List<Player> players = players("Ян", "Алина", "Марк", "Борис", "Вера", "Глеб");
        Round round = new Round(1,
                List.of(match(new Pair(players.get(0), players.get(1)),
                        new Pair(players.get(2), players.get(3)), new Score(21, 15))),
                List.of(players.get(4), players.get(5)));
        List<Standing> standings = Standings.of(
                tournament(Mode.MEXICANO, raceTo21(), players, round));

        assertThat(standings).extracting(Standing::player)
                .containsExactly(players.get(0), players.get(1), players.get(2), players.get(3),
                        players.get(4), players.get(5));
        assertThat(standings.get(4).played()).isZero();
        assertThat(standings.get(5).played()).isZero();
        assertThat(standings.get(4).averageText(',')).isEqualTo("—");
    }
}
