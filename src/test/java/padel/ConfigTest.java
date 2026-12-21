package padel;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigTest {
    @Test
    void missingTokenIsRejected() {
        assertThatThrownBy(() -> Config.from(Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PADEL_BOT_TOKEN");
    }

    @Test
    void blankTokenIsRejected() {
        assertThatThrownBy(() -> Config.from(Map.of("PADEL_BOT_TOKEN", "   ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PADEL_BOT_TOKEN");
    }

    @Test
    void defaultDbPath() {
        Config config = Config.from(Map.of("PADEL_BOT_TOKEN", "token-abc"));

        assertThat(config.dbPath()).isEqualTo(Path.of("data/padel.db"));
        assertThat(config.botToken()).isEqualTo("token-abc");
    }

    @Test
    void customDbPath() {
        Config config = Config.from(Map.of(
                "PADEL_BOT_TOKEN", "token-abc",
                "PADEL_BOT_DB_PATH", "/tmp/padel.db"));

        assertThat(config.dbPath()).isEqualTo(Path.of("/tmp/padel.db"));
    }

    @Test
    void toStringDoesNotRevealToken() {
        Config config = Config.from(Map.of("PADEL_BOT_TOKEN", "secret-token-12345"));

        assertThat(config.toString()).doesNotContain("secret-token-12345");
        assertThat(config.toString()).contains("data/padel.db");
    }

    @Test
    void oldTokenNameIsIgnored() {
        assertThatThrownBy(() -> Config.from(Map.of("BOT_TOKEN", "token-abc")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PADEL_BOT_TOKEN");
    }

    @Test
    void oldDbPathNameIsIgnored() {
        Config config = Config.from(Map.of(
                "PADEL_BOT_TOKEN", "token-abc",
                "DB_PATH", "/tmp/other.db"));

        assertThat(config.dbPath()).isEqualTo(Path.of("data/padel.db"));
    }
}
