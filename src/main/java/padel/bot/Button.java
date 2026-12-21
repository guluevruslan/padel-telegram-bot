package padel.bot;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

public record Button(String text, String data) {
    private static final int MAX_DATA_BYTES = 64;

    public Button {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(data, "data");
        if (text.isBlank()) {
            throw new IllegalArgumentException("button text must not be blank");
        }
        if (data.isBlank()) {
            throw new IllegalArgumentException("button data must not be blank");
        }
        if (data.getBytes(StandardCharsets.UTF_8).length > MAX_DATA_BYTES) {
            throw new IllegalArgumentException(
                    "button data must be at most " + MAX_DATA_BYTES + " bytes in UTF-8");
        }
    }
}
