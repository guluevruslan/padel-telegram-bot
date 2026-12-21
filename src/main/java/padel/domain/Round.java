package padel.domain;

import java.util.List;
import java.util.Objects;

public record Round(int number, List<Match> matches, List<Player> resting) {
    public Round {
        if (number < 1) {
            throw new IllegalArgumentException("number must be >= 1: " + number);
        }
        matches = List.copyOf(Objects.requireNonNull(matches, "matches"));
        resting = List.copyOf(Objects.requireNonNull(resting, "resting"));
    }

    public boolean isComplete() {
        return matches.stream().allMatch(match -> match.score() != null);
    }
}
