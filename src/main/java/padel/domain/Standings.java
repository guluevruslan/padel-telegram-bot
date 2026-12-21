package padel.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class Standings {
    private Standings() {
    }

    public static List<Standing> of(Tournament t) {
        Objects.requireNonNull(t, "t");
        List<Player> players = t.players();
        int n = players.size();
        int[] points = new int[n];
        int[] wins = new int[n];
        int[] diff = new int[n];
        int[] played = new int[n];
        int[] rested = new int[n];

        for (Round round : t.rounds()) {
            if (!round.isComplete()) {
                continue;
            }
            for (Match match : round.matches()) {
                Score score = match.score();
                addMatch(players, points, wins, diff, played, match.first(), score.first(), score.second());
                addMatch(players, points, wins, diff, played, match.second(), score.second(), score.first());
            }
            for (Player player : round.resting()) {
                rested[indexOf(players, player)]++;
            }
        }

        List<Standing> standings = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            standings.add(new Standing(players.get(i), points[i], wins[i], diff[i], played[i], rested[i]));
        }
        standings.sort(t.mode() == Mode.MEXICANO ? mexicanoOrder(players) : americanoOrder(players));
        return List.copyOf(standings);
    }

    private static Comparator<Standing> americanoOrder(List<Player> players) {
        return Comparator
                .comparingInt((Standing s) -> s.points()).reversed()
                .thenComparing(s -> s.wins(), Comparator.reverseOrder())
                .thenComparing(s -> s.diff(), Comparator.reverseOrder())
                .thenComparingInt(s -> indexOf(players, s.player()));
    }

    private static Comparator<Standing> mexicanoOrder(List<Player> players) {
        Map<Player, Integer> place = new HashMap<>();
        for (int i = 0; i < players.size(); i++) {
            place.put(players.get(i), i);
        }
        return (a, b) -> {
            if (a.played() == 0 || b.played() == 0) {
                if (a.played() != b.played()) {
                    return a.played() == 0 ? 1 : -1;
                }
                return Integer.compare(place.get(a.player()), place.get(b.player()));
            }
            int cmp = Long.compare((long) b.points() * a.played(), (long) a.points() * b.played());
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare((long) b.wins() * a.played(), (long) a.wins() * b.played());
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare((long) b.diff() * a.played(), (long) a.diff() * b.played());
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(place.get(a.player()), place.get(b.player()));
        };
    }

    private static void addMatch(List<Player> players, int[] points, int[] wins, int[] diff,
            int[] played, Pair pair, int own, int opponent) {
        int delta = own - opponent;
        for (Player player : List.of(pair.a(), pair.b())) {
            int i = indexOf(players, player);
            points[i] += own;
            diff[i] += delta;
            played[i]++;
            if (own > opponent) {
                wins[i]++;
            }
        }
    }

    private static int indexOf(List<Player> players, Player player) {
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).equals(player)) {
                return i;
            }
        }
        throw new IllegalArgumentException("player is not in the tournament: " + player.name());
    }
}
