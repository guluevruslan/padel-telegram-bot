package padel.bot;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScreenTest {
    private static final Screen PLAIN = new Screen("Просто текст", List.of(), false);

    @Test
    void threeArgumentConstructorLeavesNoStyles() {
        assertThat(PLAIN.styles()).isEmpty();
    }

    @Test
    void stylesAreCopiedAndImmutable() {
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, 4));

        Screen screen = new Screen("Текст", List.of(), false, styles);
        styles.add(new TextStyle(TextStyle.Kind.PRE, 0, 4));

        assertThat(screen.styles()).containsExactly(new TextStyle(TextStyle.Kind.BOLD, 0, 4));
        assertThatThrownBy(() -> screen.styles().add(new TextStyle(TextStyle.Kind.PRE, 1, 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullStylesAreRejected() {
        assertThatThrownBy(() -> new Screen("Текст", List.of(), false, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("styles");
    }

    @Test
    void nullStyleIsRejected() {
        assertThatThrownBy(() -> new Screen("Текст", List.of(), false,
                java.util.Arrays.asList((TextStyle) null)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("style");
    }

    @Test
    void negativeOffsetIsRejected() {
        assertThatThrownBy(() -> new TextStyle(TextStyle.Kind.BOLD, -1, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zeroLengthIsRejected() {
        assertThatThrownBy(() -> new TextStyle(TextStyle.Kind.PRE, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void styleBeyondTextIsRejected() {
        assertThatThrownBy(() -> new Screen("Текст", List.of(), false,
                List.of(new TextStyle(TextStyle.Kind.BOLD, 2, 5))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void styleEndingAtTextEndIsAllowed() {
        Screen screen = new Screen("Длинный текст", List.of(), false,
                List.of(new TextStyle(TextStyle.Kind.BOLD, 8, 5)));

        assertThat(screen.styles()).hasSize(1);
        assertThat(screen.text().substring(8, 8 + 5)).isEqualTo("текст");
    }

    @Test
    void nullKindIsRejected() {
        assertThatThrownBy(() -> new TextStyle(null, 0, 1))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("kind");
    }
}
