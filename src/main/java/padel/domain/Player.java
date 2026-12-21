package padel.domain;

import java.util.Objects;

public record Player(int id, String name) {
    private static final int MAX_NAME_LENGTH = 30;

    public Player {
        if (id < 0) {
            throw new IllegalArgumentException("id must be >= 0: " + id);
        }
        Objects.requireNonNull(name, "name");
        name = name.strip();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("name must not be empty");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("name must be at most " + MAX_NAME_LENGTH + " characters");
        }
    }
}
