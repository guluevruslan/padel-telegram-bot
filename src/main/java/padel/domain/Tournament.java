package padel.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public record Tournament(
        Mode mode,
        Scoring scoring,
        int courts,
        List<Player> players,
        List<Round> schedule,
        List<Round> rounds,
        boolean finished) {

    private static final int MIN_PLAYERS = 4;
    private static final int MAX_PLAYERS = 16;
    private static final int MIN_COURTS = 1;
    private static final int MAX_COURTS = 4;

    public Tournament {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(scoring, "scoring");
        if (courts < MIN_COURTS || courts > MAX_COURTS) {
            throw new IllegalArgumentException("courts must be in " + MIN_COURTS + ".." + MAX_COURTS + ": " + courts);
        }
        players = List.copyOf(Objects.requireNonNull(players, "players"));
        schedule = List.copyOf(Objects.requireNonNull(schedule, "schedule"));
        rounds = List.copyOf(Objects.requireNonNull(rounds, "rounds"));
        if (players.size() < MIN_PLAYERS || players.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "players must be in " + MIN_PLAYERS + ".." + MAX_PLAYERS + ": " + players.size());
        }
        checkUniqueNames(players);
        if (mode == Mode.MEXICANO && !schedule.isEmpty()) {
            throw new IllegalArgumentException("mexicano tournament has no schedule");
        }
    }

    private static void checkUniqueNames(List<Player> players) {
        Set<String> seen = new HashSet<>();
        for (Player player : players) {
            if (!seen.add(player.name().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("duplicate player name: " + player.name());
            }
        }
    }
}
