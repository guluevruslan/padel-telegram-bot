package padel.engine;

import padel.domain.Player;
import padel.domain.Round;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public final class RestPicker {
    public List<Player> pick(List<Player> players, List<Round> previousRounds, int count, Random random) {
        Objects.requireNonNull(players, "players");
        Objects.requireNonNull(previousRounds, "previousRounds");
        Objects.requireNonNull(random, "random");
        if (count < 0 || count > players.size()) {
            throw new IllegalArgumentException("count must be in 0.." + players.size() + ": " + count);
        }
        checkUniquePlayers(players);
        if (count == 0) {
            return List.of();
        }

        int n = players.size();
        int[] rests = new int[n];
        int[] lastRest = new int[n];
        Arrays.fill(lastRest, -1);
        for (int i = 0; i < previousRounds.size(); i++) {
            for (Player player : previousRounds.get(i).resting()) {
                int index = indexOf(players, player);
                rests[index]++;
                lastRest[index] = i;
            }
        }

        List<Integer> order = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            order.add(i);
        }
        Collections.shuffle(order, random);
        order.sort(Comparator
                .comparingInt((Integer i) -> rests[i])
                .thenComparingInt(i -> lastRest[i]));

        List<Player> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(players.get(order.get(i)));
        }
        return List.copyOf(result);
    }

    private static void checkUniquePlayers(List<Player> players) {
        if (new HashSet<>(players).size() != players.size()) {
            throw new IllegalArgumentException("players must be distinct");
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
