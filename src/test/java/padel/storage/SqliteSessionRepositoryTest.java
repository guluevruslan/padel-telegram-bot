package padel.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.Scoring;
import padel.domain.ScoringType;
import padel.domain.Tournament;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.ChatSession;
import padel.session.Phase;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SqliteSessionRepositoryTest {
    private static final long CHAT = 42L;
    private static final long OWNER = 100L;

    private static final Player ANNA = new Player(0, "Анна");
    private static final Player BORIS = new Player(1, "Борис");
    private static final Player VERA = new Player(2, "Вера");
    private static final Player GLEB = new Player(3, "Глеб");
    private static final Player DARIA = new Player(4, "Дарья");
    private static final Player EGOR = new Player(5, "Егор");

    @TempDir
    Path tempDir;

    private static Tournament runningTournament() {
        Round first = new Round(1,
                List.of(new Match(1, new Pair(ANNA, BORIS), new Pair(VERA, GLEB), new Score(21, 14))),
                List.of(DARIA, EGOR));
        Round second = new Round(2,
                List.of(new Match(1, new Pair(ANNA, VERA), new Pair(BORIS, EGOR), null)),
                List.of(DARIA, GLEB));
        return new Tournament(
                Mode.MEXICANO,
                new Scoring(ScoringType.TOTAL, 21),
                1,
                List.of(ANNA, BORIS, VERA, GLEB, DARIA, EGOR),
                List.of(),
                List.of(first, second),
                false);
    }

    private static ChatSession runningSession() {
        return new ChatSession(CHAT, OWNER, Phase.PLAYING, Mode.MEXICANO, ScoringType.TOTAL,
                21, 1, List.of("Анна", "Борис", "Вера", "Глеб", "Дарья", "Егор"), runningTournament(), null);
    }

    @Test
    void createsDatabaseFolderAndTable() {
        Path file = tempDir.resolve("data/nested/padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        assertThat(Files.isDirectory(tempDir.resolve("data/nested"))).isTrue();

        ChatSession session = runningSession();
        repository.save(session);

        assertThat(Files.isRegularFile(file)).isTrue();
        assertThat(repository.find(CHAT)).contains(session);
    }

    @Test
    void restoresRunningTournamentSessionInNewInstance() {
        Path file = tempDir.resolve("padel.db");
        ChatSession session = runningSession();
        new SqliteSessionRepository(file).save(session);

        Optional<ChatSession> restored = new SqliteSessionRepository(file).find(CHAT);

        assertThat(restored).contains(session);
        Tournament tournament = restored.orElseThrow().tournament();
        assertThat(tournament.rounds().get(0).matches().get(0).score()).isEqualTo(new Score(21, 14));
        assertThat(tournament.rounds().get(1).matches().get(0).score()).isNull();
        assertThat(tournament.rounds().get(0).resting()).containsExactly(DARIA, EGOR);
    }

    @Test
    void restoresSetupSessionWithNullFields() {
        Path file = tempDir.resolve("padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        ChatSession empty = new ChatSession(CHAT, OWNER, Phase.CHOOSE_MODE,
                null, null, null, null, List.of(), null, null);
        ChatSession partial = new ChatSession(CHAT + 1, OWNER, Phase.ENTER_PLAYERS,
                Mode.AMERICANO, ScoringType.RACE_TO, 16, null, List.of("Анна"), null, null);

        repository.save(empty);
        repository.save(partial);

        assertThat(new SqliteSessionRepository(file).find(CHAT)).contains(empty);
        assertThat(new SqliteSessionRepository(file).find(CHAT + 1)).contains(partial);
        assertThat(empty.mode()).isNull();
        assertThat(empty.scoringType()).isNull();
        assertThat(empty.points()).isNull();
        assertThat(empty.courts()).isNull();
        assertThat(empty.tournament()).isNull();
        assertThat(empty.names()).isEmpty();
    }

    @Test
    void saveUpdatesExistingRecord() {
        Path file = tempDir.resolve("padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        ChatSession created = new ChatSession(CHAT, OWNER, Phase.CHOOSE_MODE,
                null, null, null, null, List.of(), null, null);
        repository.save(created);
        ChatSession started = runningSession();
        repository.save(started);

        assertThat(repository.find(CHAT)).contains(started);

        ChatSession finished = started.withPhase(Phase.FINISHED);
        repository.save(finished);
        assertThat(repository.find(CHAT)).contains(finished);
    }

    @Test
    void chatsDoNotAffectEachOther() {
        Path file = tempDir.resolve("padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        ChatSession first = runningSession();
        ChatSession second = new ChatSession(CHAT + 1, OWNER + 1, Phase.ENTER_PLAYERS,
                Mode.AMERICANO, ScoringType.RACE_TO, 16, 2, List.of("Игрок1", "Игрок2"), null, null);

        repository.save(first);
        repository.save(second);
        repository.save(first.withPhase(Phase.FINISHED));

        assertThat(repository.find(CHAT)).contains(first.withPhase(Phase.FINISHED));
        assertThat(repository.find(CHAT + 1)).contains(second);
    }

    @Test
    void deleteRemovesOnlyItsSession() {
        Path file = tempDir.resolve("padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        ChatSession first = runningSession();
        ChatSession second = new ChatSession(CHAT + 1, OWNER, Phase.CHOOSE_SCORING,
                Mode.MEXICANO, null, null, null, List.of(), null, null);
        repository.save(first);
        repository.save(second);

        repository.delete(CHAT);

        assertThat(repository.find(CHAT)).isEmpty();
        assertThat(repository.find(CHAT + 1)).contains(second);
    }

    @Test
    void findUnknownChatIsEmptyAndDeleteIsIdempotent() {
        Path file = tempDir.resolve("padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        assertThat(repository.find(777L)).isEmpty();
        repository.delete(777L);
        assertThat(repository.find(777L)).isEmpty();
    }

    @Test
    void languageIsSavedAndReadFromSQLite() {
        Path file = tempDir.resolve("padel.db");
        SessionRepository repository = new SqliteSessionRepository(file);

        repository.save(runningSession().withLanguage(Language.EN));

        ChatSession restored = new SqliteSessionRepository(file).find(CHAT).orElseThrow();
        assertThat(restored.language()).isEqualTo(Language.EN);
        assertThat(restored.texts()).isSameAs(Texts.of(Language.EN));
    }

    @Test
    void spanishLanguageSurvivesRestartOfRepository() {
        Path file = tempDir.resolve("padel.db");
        new SqliteSessionRepository(file).save(runningSession().withLanguage(Language.ES));

        ChatSession restored = new SqliteSessionRepository(file).find(CHAT).orElseThrow();
        assertThat(restored.language()).isEqualTo(Language.ES);
        assertThat(restored.texts().get("answer.stale")).isEqualTo("Este botón ya no es válido");
    }

    @Test
    void readsOldJsonWithoutLanguageAndUsesRussianTexts() throws Exception {
        Path file = tempDir.resolve("padel.db");
        new SqliteSessionRepository(file);

        String oldJson = "{\"chatId\":42,\"ownerId\":100,\"phase\":\"PLAYING\",\"mode\":\"MEXICANO\","
                + "\"scoringType\":\"TOTAL\",\"points\":21,\"courts\":1,"
                + "\"names\":[\"Анна\",\"Борис\",\"Вера\",\"Глеб\"],"
                + "\"tournament\":{\"mode\":\"MEXICANO\",\"scoring\":{\"type\":\"TOTAL\",\"points\":21},"
                + "\"courts\":1,"
                + "\"players\":[{\"id\":0,\"name\":\"Анна\"},{\"id\":1,\"name\":\"Борис\"},"
                + "{\"id\":2,\"name\":\"Вера\"},{\"id\":3,\"name\":\"Глеб\"}],"
                + "\"schedule\":[],"
                + "\"rounds\":[{\"number\":1,\"matches\":[{\"court\":1,"
                + "\"first\":{\"a\":{\"id\":0,\"name\":\"Анна\"},\"b\":{\"id\":1,\"name\":\"Борис\"}},"
                + "\"second\":{\"a\":{\"id\":2,\"name\":\"Вера\"},\"b\":{\"id\":3,\"name\":\"Глеб\"}},"
                + "\"score\":{\"first\":21,\"second\":15}}],\"resting\":[]}],"
                + "\"finished\":false}}";
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO sessions (chat_id, payload, updated_at) VALUES (?, ?, ?)")) {
            insert.setLong(1, CHAT);
            insert.setString(2, oldJson);
            insert.setString(3, "2026-01-01T00:00:00Z");
            insert.executeUpdate();
        }

        ChatSession session = new SqliteSessionRepository(file).find(CHAT).orElseThrow();

        assertThat(session.language()).isNull();
        assertThat(session.phase()).isEqualTo(Phase.PLAYING);
        assertThat(session.tournament()).isNotNull();
        assertThat(session.tournament().rounds()).hasSize(1);
        assertThat(session.texts().get("finish.confirm")).isEqualTo("Завершить турнир?");
        assertThat(session.texts().decimalSeparator()).isEqualTo(',');
    }
}
