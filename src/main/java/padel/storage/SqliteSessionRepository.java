package padel.storage;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import padel.domain.Round;
import padel.session.ChatSession;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class SqliteSessionRepository implements SessionRepository {
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS sessions (
                chat_id INTEGER PRIMARY KEY,
                payload TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """;

    private static final String SELECT_BY_CHAT = "SELECT payload FROM sessions WHERE chat_id = ?";

    private static final String UPSERT = """
            INSERT INTO sessions (chat_id, payload, updated_at) VALUES (?, ?, ?)
            ON CONFLICT (chat_id) DO UPDATE SET payload = excluded.payload, updated_at = excluded.updated_at
            """;

    private static final String DELETE_BY_CHAT = "DELETE FROM sessions WHERE chat_id = ?";

    @JsonIgnoreProperties("complete")
    private abstract static class RoundMixin {
    }

    private final String url;
    private final ObjectMapper mapper = createMapper();

    private static ObjectMapper createMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.addMixIn(Round.class, RoundMixin.class);
        mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        return mapper;
    }

    public SqliteSessionRepository(Path file) {
        Objects.requireNonNull(file, "file");
        Path absolute = file.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new UncheckedIOException("cannot create database folder: " + parent, e);
            }
        }
        this.url = "jdbc:sqlite:" + absolute;
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(CREATE_TABLE)) {
            statement.execute();
        } catch (SQLException e) {
            throw failure("cannot create table sessions", e);
        }
    }

    @Override
    public Optional<ChatSession> find(long chatId) {
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_CHAT)) {
            statement.setLong(1, chatId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(read(result.getString("payload")));
            }
        } catch (SQLException e) {
            throw failure("cannot find session " + chatId, e);
        }
    }

    @Override
    public void save(ChatSession session) {
        Objects.requireNonNull(session, "session");
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(UPSERT)) {
            statement.setLong(1, session.chatId());
            statement.setString(2, write(session));
            statement.setString(3, Instant.now().toString());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw failure("cannot save session " + session.chatId(), e);
        }
    }

    @Override
    public void delete(long chatId) {
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(DELETE_BY_CHAT)) {
            statement.setLong(1, chatId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw failure("cannot delete session " + chatId, e);
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private String write(ChatSession session) {
        try {
            return mapper.writeValueAsString(session);
        } catch (JsonProcessingException e) {
            throw failure("cannot serialize session " + session.chatId(), e);
        }
    }

    private ChatSession read(String payload) {
        try {
            return mapper.readValue(payload, ChatSession.class);
        } catch (JsonProcessingException e) {
            throw failure("cannot deserialize session", e);
        }
    }

    private static IllegalStateException failure(String message, Exception cause) {
        return new IllegalStateException(message, cause);
    }
}
