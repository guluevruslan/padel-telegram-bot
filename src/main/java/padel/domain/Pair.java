package padel.domain;

import java.util.Objects;

public record Pair(Player a, Player b) {
    public Pair {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        if (a.id() == b.id()) {
            throw new IllegalArgumentException("pair must have two different players");
        }
    }
}
