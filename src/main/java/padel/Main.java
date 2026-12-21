package padel;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.exceptions.TelegramApiErrorResponseException;
import padel.bot.BotController;
import padel.storage.SqliteSessionRepository;
import padel.telegram.TelegramGateway;
import padel.telegram.UpdateRouter;

import java.io.PrintStream;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

public final class Main {
    public static final String BOT_NAME = "Padel bot";

    private Main() {
    }

    public static int run(Map<String, String> env, PrintStream err) {
        final Config config;
        try {
            config = Config.from(env);
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            return 1;
        }
        try {
            var sessions = new SqliteSessionRepository(config.dbPath());
            var gateway = new TelegramGateway(new OkHttpTelegramClient(config.botToken()));
            var controller = new BotController(sessions, gateway, new Random());
            var router = new UpdateRouter(controller);
            try (var application = new TelegramBotsLongPollingApplication()) {
                application.registerBot(config.botToken(), router);
                System.out.println(BOT_NAME + " started");
                new CountDownLatch(1).await();
            }
            return 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            err.println("Startup interrupted: " + e.getMessage());
            return 1;
        } catch (Exception e) {
            err.println(startupError(e));
            return 1;
        }
    }

    static String startupError(Exception e) {
        if (e instanceof TelegramApiErrorResponseException
                && (e.toString().startsWith("401:") || e.toString().startsWith("404:"))) {
            return "Failed to start bot: Telegram rejected the token, check PADEL_BOT_TOKEN";
        }
        String message = e.getMessage();
        if (message == null || message.isEmpty()) {
            message = e.toString();
        }
        return "Failed to start bot: " + message;
    }

    public static void main(String[] args) {
        if (System.getProperty("java.awt.headless") == null) {
            System.setProperty("java.awt.headless", "true");
        }
        int code = run(System.getenv(), System.err);
        if (code != 0) {
            System.exit(code);
        }
    }
}
