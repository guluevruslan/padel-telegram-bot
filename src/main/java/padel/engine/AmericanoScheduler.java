package padel.engine;

import padel.domain.Match;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class AmericanoScheduler {
    private static final int MIN_PLAYERS = 4;
    private static final int MAX_PLAYERS = 16;
    private static final int MIN_COURTS = 1;
    private static final int MAX_COURTS = 4;

    private AmericanoScheduler() {
    }

    public static int roundCount(int players, int courts) {
        int n = checkPlayerCount(players);
        int c = actualCourts(n, courts);
        int partnerships = n * (n - 1);
        for (int rounds = 1; ; rounds++) {
            int slots = 4 * c * rounds;
            if (slots >= partnerships && slots % n == 0) {
                return rounds;
            }
        }
    }

    public static List<Round> schedule(List<Player> players, int courts, Random random) {
        Objects.requireNonNull(players, "players");
        Objects.requireNonNull(random, "random");
        int n = checkPlayerCount(players.size());
        int c = actualCourts(n, courts);
        int roundTotal = roundCount(n, courts);
        int matchesPerPlayer = 4 * c * roundTotal / n;

        List<Player> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled, random);
        Player[] table = shuffled.toArray(new Player[0]);

        List<List<int[]>> bags = new ArrayList<>(roundTotal);
        List<List<int[]>> circle = circleClasses(n);
        if (n % 2 == 0) {
            for (int i = 0; i < matchesPerPlayer; i++) {
                bags.add(copyOf(circle.get(i % (n - 1))));
            }
        } else {
            for (int i = 0; i < n; i++) {
                bags.add(copyOf(circle.get(i)));
            }
        }
        while (bags.size() < roundTotal) {
            bags.add(new ArrayList<>());
        }
        if (n % 2 == 1) {
            int extra = matchesPerPlayer - (n - 1);
            for (int j = 0; j < extra / 2; j++) {
                int k = j % ((n - 1) / 2) + 2;
                for (int i = 0; i < n; i++) {
                    placePair(bags, i, (i + k - 1) % n);
                }
            }
        }

        balance(bags, n);

        Map<Long, Integer> opponents = new HashMap<>();
        List<List<Match>> byBag = new ArrayList<>(roundTotal);
        for (List<int[]> bag : bags) {
            byBag.add(formMatches(bag, table, c, opponents));
        }

        List<Integer> order = orderBags(bags, n);

        List<Round> rounds = new ArrayList<>(roundTotal);
        for (int number = 0; number < roundTotal; number++) {
            List<Match> matches = byBag.get(order.get(number));
            Set<Player> playing = new HashSet<>();
            for (Match match : matches) {
                playing.add(match.first().a());
                playing.add(match.first().b());
                playing.add(match.second().a());
                playing.add(match.second().b());
            }
            List<Player> resting = new ArrayList<>();
            for (Player player : players) {
                if (!playing.contains(player)) {
                    resting.add(player);
                }
            }
            rounds.add(new Round(number + 1, matches, resting));
        }
        return List.copyOf(rounds);
    }

    private static int checkPlayerCount(int players) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "players must be in " + MIN_PLAYERS + ".." + MAX_PLAYERS + ": " + players);
        }
        return players;
    }

    private static int actualCourts(int n, int courts) {
        if (courts < MIN_COURTS || courts > MAX_COURTS) {
            throw new IllegalArgumentException(
                    "courts must be in " + MIN_COURTS + ".." + MAX_COURTS + ": " + courts);
        }
        return Math.min(courts, n / 4);
    }

    private static List<List<int[]>> circleClasses(int n) {
        int virtual = n % 2 == 0 ? n : n + 1;
        int classCount = virtual - 1;
        List<List<int[]>> classes = new ArrayList<>(classCount);
        for (int r = 0; r < classCount; r++) {
            List<int[]> pairs = new ArrayList<>();
            addPair(pairs, virtual - 1, r, n);
            for (int i = 1; i < virtual / 2; i++) {
                addPair(pairs, (r + i) % (virtual - 1), (r - i + virtual - 1) % (virtual - 1), n);
            }
            classes.add(pairs);
        }
        return classes;
    }

    private static void addPair(List<int[]> pairs, int a, int b, int n) {
        if (a >= n || b >= n) {
            return;
        }
        pairs.add(new int[]{Math.min(a, b), Math.max(a, b)});
    }

    private static List<int[]> copyOf(List<int[]> pairs) {
        List<int[]> copy = new ArrayList<>(pairs.size());
        for (int[] pair : pairs) {
            copy.add(new int[]{pair[0], pair[1]});
        }
        return copy;
    }

    private static void placePair(List<List<int[]>> bags, int a, int b) {
        int low = Math.min(a, b);
        int high = Math.max(a, b);
        for (List<int[]> bag : bags) {
            if (isFree(bag, low) && isFree(bag, high)) {
                bag.add(new int[]{low, high});
                return;
            }
        }
        throw new IllegalStateException("no class for pair " + low + "-" + high);
    }

    private static boolean isFree(List<int[]> bag, int player) {
        for (int[] pair : bag) {
            if (pair[0] == player || pair[1] == player) {
                return false;
            }
        }
        return true;
    }

    private static void balance(List<List<int[]>> bags, int n) {
        while (true) {
            int maxIndex = -1;
            int maxSize = -1;
            int minIndex = -1;
            int minSize = Integer.MAX_VALUE;
            for (int i = 0; i < bags.size(); i++) {
                int size = bags.get(i).size();
                if (size > maxSize) {
                    maxSize = size;
                    maxIndex = i;
                }
                if (size < minSize) {
                    minSize = size;
                    minIndex = i;
                }
            }
            if (maxSize - minSize <= 1) {
                return;
            }
            swapComponent(bags, n, maxIndex, minIndex);
        }
    }

    private static void swapComponent(List<List<int[]>> bags, int n, int fromIndex, int toIndex) {
        List<int[]> from = bags.get(fromIndex);
        List<int[]> to = bags.get(toIndex);
        int fromSize = from.size();
        int total = fromSize + to.size();

        List<List<Integer>> nodesOfPlayer = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            nodesOfPlayer.add(new ArrayList<>(2));
        }
        for (int node = 0; node < total; node++) {
            int[] pair = node < fromSize ? from.get(node) : to.get(node - fromSize);
            nodesOfPlayer.get(pair[0]).add(node);
            nodesOfPlayer.get(pair[1]).add(node);
        }

        boolean[] visited = new boolean[total];
        for (int start = 0; start < total; start++) {
            if (visited[start]) {
                continue;
            }
            List<Integer> component = new ArrayList<>();
            Deque<Integer> queue = new ArrayDeque<>();
            queue.add(start);
            visited[start] = true;
            int fromCount = 0;
            while (!queue.isEmpty()) {
                int node = queue.poll();
                component.add(node);
                if (node < fromSize) {
                    fromCount++;
                }
                int[] pair = node < fromSize ? from.get(node) : to.get(node - fromSize);
                for (int player : pair) {
                    for (int other : nodesOfPlayer.get(player)) {
                        if (!visited[other]) {
                            visited[other] = true;
                            queue.add(other);
                        }
                    }
                }
            }
            if (fromCount == component.size() - fromCount + 1) {
                boolean[] inComponent = new boolean[total];
                for (int node : component) {
                    inComponent[node] = true;
                }
                List<int[]> newFrom = new ArrayList<>();
                List<int[]> newTo = new ArrayList<>();
                for (int node = 0; node < total; node++) {
                    int[] pair = node < fromSize ? from.get(node) : to.get(node - fromSize);
                    boolean wasFrom = node < fromSize;
                    if (wasFrom == inComponent[node]) {
                        newFrom.add(pair);
                    } else {
                        newTo.add(pair);
                    }
                }
                bags.set(fromIndex, newFrom);
                bags.set(toIndex, newTo);
                return;
            }
        }
        throw new IllegalStateException("cannot balance classes " + fromIndex + " and " + toIndex);
    }

    private static List<Match> formMatches(
            List<int[]> pairs, Player[] table, int courts, Map<Long, Integer> opponents) {
        int size = pairs.size();
        int[] partner = new int[size];
        Arrays.fill(partner, -1);
        int[] best = new int[size];
        int[] bestCost = {Integer.MAX_VALUE};
        pairUp(pairs, partner, 0, best, bestCost, opponents);

        List<Match> matches = new ArrayList<>(courts);
        for (int i = 0; i < size; i++) {
            if (best[i] > i) {
                int[] first = pairs.get(i);
                int[] second = pairs.get(best[i]);
                matches.add(new Match(
                        matches.size() + 1,
                        new Pair(table[first[0]], table[first[1]]),
                        new Pair(table[second[0]], table[second[1]]),
                        null));
                for (int a : first) {
                    for (int b : second) {
                        opponents.merge(key(a, b), 1, Integer::sum);
                    }
                }
            }
        }
        return matches;
    }

    private static void pairUp(
            List<int[]> pairs,
            int[] partner,
            int start,
            int[] best,
            int[] bestCost,
            Map<Long, Integer> opponents) {
        int size = pairs.size();
        int i = start;
        while (i < size && partner[i] != -1) {
            i++;
        }
        if (i == size) {
            int cost = matchingCost(pairs, partner, opponents);
            if (cost < bestCost[0]) {
                bestCost[0] = cost;
                System.arraycopy(partner, 0, best, 0, size);
            }
            return;
        }
        for (int j = i + 1; j < size; j++) {
            if (partner[j] == -1) {
                partner[i] = j;
                partner[j] = i;
                pairUp(pairs, partner, i + 1, best, bestCost, opponents);
                partner[i] = -1;
                partner[j] = -1;
            }
        }
    }

    private static int matchingCost(
            List<int[]> pairs, int[] partner, Map<Long, Integer> opponents) {
        int cost = 0;
        for (int i = 0; i < pairs.size(); i++) {
            if (partner[i] > i) {
                int[] first = pairs.get(i);
                int[] second = pairs.get(partner[i]);
                for (int a : first) {
                    for (int b : second) {
                        cost += opponents.getOrDefault(key(a, b), 0);
                    }
                }
            }
        }
        return cost;
    }

    private static List<Integer> orderBags(List<List<int[]>> bags, int n) {
        int[] played = new int[n];
        boolean[] used = new boolean[bags.size()];
        List<Integer> order = new ArrayList<>(bags.size());
        for (int step = 0; step < bags.size(); step++) {
            int bestIndex = -1;
            int bestSpread = Integer.MAX_VALUE;
            int[] bestPlayed = null;
            for (int index = 0; index < bags.size(); index++) {
                if (used[index]) {
                    continue;
                }
                int[] next = played.clone();
                for (int[] pair : bags.get(index)) {
                    next[pair[0]]++;
                    next[pair[1]]++;
                }
                int spread = spread(next);
                if (spread < bestSpread) {
                    bestSpread = spread;
                    bestIndex = index;
                    bestPlayed = next;
                }
            }
            used[bestIndex] = true;
            order.add(bestIndex);
            played = bestPlayed;
        }
        return order;
    }

    private static int spread(int[] counts) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int count : counts) {
            if (count < min) {
                min = count;
            }
            if (count > max) {
                max = count;
            }
        }
        return max - min;
    }

    private static long key(int a, int b) {
        return Math.min(a, b) * 32L + Math.max(a, b);
    }
}
