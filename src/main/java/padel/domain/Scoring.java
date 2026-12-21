package padel.domain;

import java.util.Objects;

public record Scoring(ScoringType type, int points) {
    private static final int MIN_POINTS = 5;
    private static final int MAX_POINTS = 63;

    public Scoring {
        Objects.requireNonNull(type, "type");
        if (points < MIN_POINTS || points > MAX_POINTS) {
            throw new IllegalArgumentException("points must be in " + MIN_POINTS + ".." + MAX_POINTS + ": " + points);
        }
        if (type == ScoringType.TOTAL && points % 2 == 0) {
            throw new IllegalArgumentException("TOTAL points must be odd: " + points);
        }
    }

    public boolean isValid(int first, int second) {
        return switch (type) {
            case RACE_TO -> (first == points && second >= 0 && second < points)
                    || (second == points && first >= 0 && first < points);
            case TOTAL -> first >= 0 && second >= 0 && first + second == points;
        };
    }
}
