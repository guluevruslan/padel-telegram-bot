package padel.bot;

import java.util.Objects;

public record TextStyle(Kind kind, int offset, int length) {
    public enum Kind {
        BOLD,
        PRE
    }

    public TextStyle {
        Objects.requireNonNull(kind, "kind");
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative: " + offset);
        }
        if (length <= 0) {
            throw new IllegalArgumentException("length must be positive: " + length);
        }
    }
}
