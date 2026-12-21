package padel.bot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record Screen(String text, List<List<Button>> rows, boolean forceReply, List<TextStyle> styles) {
    private static final int MAX_BUTTONS_IN_ROW = 8;

    public Screen(String text, List<List<Button>> rows, boolean forceReply) {
        this(text, rows, forceReply, List.of());
    }

    public Screen {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(rows, "rows");
        List<List<Button>> copy = new ArrayList<>(rows.size());
        for (List<Button> row : rows) {
            Objects.requireNonNull(row, "row");
            if (row.isEmpty()) {
                throw new IllegalArgumentException("button row must not be empty");
            }
            if (row.size() > MAX_BUTTONS_IN_ROW) {
                throw new IllegalArgumentException(
                        "button row must have at most " + MAX_BUTTONS_IN_ROW + " buttons: " + row.size());
            }
            copy.add(List.copyOf(row));
        }
        rows = List.copyOf(copy);
        if (forceReply && !rows.isEmpty()) {
            throw new IllegalArgumentException("forceReply screen must not have buttons");
        }
        Objects.requireNonNull(styles, "styles");
        List<TextStyle> styleCopy = new ArrayList<>(styles.size());
        for (TextStyle style : styles) {
            Objects.requireNonNull(style, "style");
            if (style.offset() + (long) style.length() > text.length()) {
                throw new IllegalArgumentException(
                        "style " + style.kind() + " goes beyond the text: " + style);
            }
            styleCopy.add(style);
        }
        styles = List.copyOf(styleCopy);
    }
}
