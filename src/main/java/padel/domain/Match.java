package padel.domain;

import java.util.Objects;

public record Match(int court, Pair first, Pair second, Score score) {
    public Match {
        if (court < 1) {
            throw new IllegalArgumentException("court must be >= 1: " + court);
        }
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        if (sharesPlayer(first, second)) {
            throw new IllegalArgumentException("the same player cannot be in both pairs");
        }
    }

    private static boolean sharesPlayer(Pair first, Pair second) {
        return first.a().id() == second.a().id()
                || first.a().id() == second.b().id()
                || first.b().id() == second.a().id()
                || first.b().id() == second.b().id();
    }

    public Match withScore(Score score) {
        return new Match(court, first, second, score);
    }
}
