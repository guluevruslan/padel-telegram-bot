package padel;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public record Config(String botToken, Path dbPath) {
    public static final String DEFAULT_DB_PATH = "data/padel.db";

    public static Config from(Map<String, String> env) {
        Objects.requireNonNull(env, "env");
        String token = env.get("PADEL_BOT_TOKEN");
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Environment variable PADEL_BOT_TOKEN is not set");
        }
        String dbPath = env.get("PADEL_BOT_DB_PATH");
        if (dbPath == null || dbPath.isBlank()) {
            dbPath = DEFAULT_DB_PATH;
        }
        return new Config(token, Path.of(dbPath));
    }

    @Override
    public String toString() {
        return "Config{dbPath=" + dbPath + "}";
    }
}
