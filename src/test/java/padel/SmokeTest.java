package padel;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.longpolling.exceptions.TelegramApiErrorResponseException;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SmokeTest {
    @Test
    void botNameIsPrinted() {
        assertThat(Main.BOT_NAME).isEqualTo("Padel bot");
    }

    @Test
    void mainRuns() {
        var err = new ByteArrayOutputStream();

        int code = Main.run(Map.of(), new PrintStream(err, true, StandardCharsets.UTF_8));

        assertThat(code).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("PADEL_BOT_TOKEN");
    }

    @Test
    void startupErrorExplainsRejectedToken() {
        var e = new TelegramApiErrorResponseException(401, "");

        assertThat(Main.startupError(e))
                .isEqualTo("Failed to start bot: Telegram rejected the token, check PADEL_BOT_TOKEN");
    }

    @Test
    void startupErrorFallsBackToStringWhenMessageEmpty() {
        var e = new TelegramApiErrorResponseException(500, "");

        assertThat(Main.startupError(e)).isEqualTo("Failed to start bot: " + e);
    }

    @Test
    void startupErrorUsesMessageWhenPresent() {
        var e = new RuntimeException("something broke");

        assertThat(Main.startupError(e))
                .isEqualTo("Failed to start bot: something broke");
    }
}
