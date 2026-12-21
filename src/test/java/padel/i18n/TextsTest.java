package padel.i18n;

import org.junit.jupiter.api.Test;
import padel.engine.TournamentException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextsTest {
    @Test
    void messagesAreReadAsUtf8NotAsSystemCharset() throws IOException {
        byte[] raw = resourceBytes();

        assertThat(new String(raw, StandardCharsets.UTF_8)).contains("Завершить турнир?");
        assertThat(new String(raw, StandardCharsets.ISO_8859_1)).doesNotContain("Завершить турнир?");

        assertThat(Texts.of(Language.RU).get("finish.confirm")).isEqualTo("Завершить турнир?");
        assertThat(Texts.of(Language.RU).get("players.example"))
                .isEqualTo("Иван\nПётр К.\nАнна");
    }

    @Test
    void sameLanguageReturnsSameInstanceSoFileIsReadOnce() {
        Texts first = Texts.of(Language.RU);
        Texts second = Texts.of(Language.RU);

        assertThat(second).isSameAs(first);
        for (Language language : Language.values()) {
            assertThat(Texts.of(language)).isSameAs(Texts.of(language));
        }
    }

    @Test
    void substitutesPlaceholdersInOrder() {
        Texts texts = texts("score=Корт {0}: {1} — {2}, {3}:{4}\n");

        assertThat(texts.get("score", 1, "Иван", "Пётр", 11, 10))
                .isEqualTo("Корт 1: Иван — Пётр, 11:10");
    }

    @Test
    void substitutedValueIsNotParsedAgain() {
        Texts texts = texts("greet=Привет, {0}!\n");

        assertThat(texts.get("greet", "{1}")).isEqualTo("Привет, {1}!");
        assertThat(texts.get("greet", "$1")).isEqualTo("Привет, $1!");
    }

    @Test
    void apostropheInTextStaysAsIs() {
        Texts texts = texts("note=Счёт не изменился: '0:0'\n");

        assertThat(texts.get("note")).isEqualTo("Счёт не изменился: '0:0'");
    }

    @Test
    void missingKeyThrowsExceptionWithKeyName() {
        Texts texts = texts("known=Есть\n");

        assertThatThrownBy(() -> texts.get("missing.key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing.key");
    }

    @Test
    void missingArgumentThrowsExceptionWithKeyName() {
        Texts texts = texts("greet=Привет, {0} и {1}!\n");

        assertThatThrownBy(() -> texts.get("greet", "Иван"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("greet");
    }

    @Test
    void tournamentExceptionKeepsKeyArgsAndEnglishText() {
        TournamentException exception = new TournamentException("error.roundNotStarted", 3);

        assertThat(exception.getMessage()).isEqualTo("Round 3 has not started yet");
        assertThat(exception.key()).isEqualTo("error.roundNotStarted");
        assertThat(exception.args()).containsExactly(3);

        assertThatThrownBy(() -> new TournamentException("missing.key"))
                .hasMessageContaining("missing.key");
    }

    @Test
    void russianDecimalSeparatorIsComma() {
        assertThat(Texts.of(Language.RU).decimalSeparator()).isEqualTo(',');
    }

    @Test
    void pluralUsesRussianRules() {
        Texts texts = Texts.of(Language.RU);

        assertThat(texts.plural("rounds.count", 1)).isEqualTo("раунд");
        assertThat(texts.plural("rounds.count", 2)).isEqualTo("раунда");
        assertThat(texts.plural("rounds.count", 5)).isEqualTo("раундов");
        assertThat(texts.plural("rounds.count", 11)).isEqualTo("раундов");
        assertThat(texts.plural("rounds.count", 14)).isEqualTo("раундов");
        assertThat(texts.plural("rounds.count", 21)).isEqualTo("раунд");
        assertThat(texts.plural("rounds.count", 22)).isEqualTo("раунда");
        assertThat(texts.plural("rounds.count", 111)).isEqualTo("раундов");

        assertThat(Texts.pluralForms(1, "раунд", "раунда", "раундов")).isEqualTo("раунд");
        assertThat(Texts.pluralForms(2, "раунд", "раунда", "раундов")).isEqualTo("раунда");
        assertThat(Texts.pluralForms(5, "раунд", "раунда", "раундов")).isEqualTo("раундов");
    }

    @Test
    void pluralUsesEnglishAndSpanishRules() {
        Texts en = Texts.of(Language.EN);
        assertThat(en.plural("rounds.count", 1)).isEqualTo("round");
        assertThat(en.plural("rounds.count", 0)).isEqualTo("rounds");
        assertThat(en.plural("rounds.count", 2)).isEqualTo("rounds");
        assertThat(en.plural("rounds.count", 21)).isEqualTo("rounds");
        assertThat(en.plural("players.count", 1)).isEqualTo("player");
        assertThat(en.plural("players.count", 16)).isEqualTo("players");
        assertThat(en.plural("points.count", 1)).isEqualTo("point");
        assertThat(en.plural("points.count", 82)).isEqualTo("points");

        Texts es = Texts.of(Language.ES);
        assertThat(es.plural("rounds.count", 1)).isEqualTo("ronda");
        assertThat(es.plural("rounds.count", 2)).isEqualTo("rondas");
        assertThat(es.plural("rounds.count", 111)).isEqualTo("rondas");
        assertThat(es.plural("players.count", 1)).isEqualTo("jugador");
        assertThat(es.plural("players.count", 4)).isEqualTo("jugadores");
        assertThat(es.plural("points.count", 1)).isEqualTo("punto");
        assertThat(es.plural("points.count", 56)).isEqualTo("puntos");
    }

    @Test
    void decimalSeparatorsAreCommaDotComma() {
        assertThat(Texts.of(Language.RU).decimalSeparator()).isEqualTo(',');
        assertThat(Texts.of(Language.EN).decimalSeparator()).isEqualTo('.');
        assertThat(Texts.of(Language.ES).decimalSeparator()).isEqualTo(',');
    }

    @Test
    void allLanguagesShareTheSameKeysAndPlaceholders() throws IOException {
        Properties ru = messages("ru");
        Properties en = messages("en");
        Properties es = messages("es");

        assertThat(baseKeys(en)).isEqualTo(baseKeys(ru));
        assertThat(baseKeys(es)).isEqualTo(baseKeys(ru));

        for (String key : plainKeys(ru)) {
            String ruValue = ru.getProperty(key);
            String enValue = en.getProperty(key);
            String esValue = es.getProperty(key);
            assertThat(ruValue).as("blank value ru:%s", key).isNotBlank();
            assertThat(enValue).as("blank value en:%s", key).isNotBlank();
            assertThat(esValue).as("blank value es:%s", key).isNotBlank();
            assertThat(placeholders(enValue)).as("placeholders en:%s", key)
                    .isEqualTo(placeholders(ruValue));
            assertThat(placeholders(esValue)).as("placeholders es:%s", key)
                    .isEqualTo(placeholders(ruValue));
        }

        for (String family : pluralFamilies(ru)) {
            assertThat(ru.stringPropertyNames()).contains(family + ".one", family + ".few", family + ".many");
            assertThat(en.stringPropertyNames()).contains(family + ".one", family + ".many");
            assertThat(es.stringPropertyNames()).contains(family + ".one", family + ".many");
            assertThat(en.stringPropertyNames()).doesNotContain(family + ".few");
            assertThat(es.stringPropertyNames()).doesNotContain(family + ".few");
        }
    }

    @Test
    void englishAndSpanishHaveNoCyrillicExceptRussianLanguageName() throws IOException {
        for (String code : List.of("en", "es")) {
            Properties messages = messages(code);
            for (String key : messages.stringPropertyNames()) {
                if (key.equals("button.languageRu") || key.equals("screen.chooseLanguage")) {
                    continue;
                }
                assertThat(messages.getProperty(key))
                        .as("%s:%s", code, key)
                        .doesNotContainPattern("[\\u0400-\\u04FF]");
            }
        }
        assertThat(messages("en").getProperty("button.languageRu")).isEqualTo("🇷🇺 Русский");
        assertThat(messages("es").getProperty("button.languageRu")).isEqualTo("🇷🇺 Русский");
    }

    @Test
    void correctionTextsOnAllLanguages() {
        assertThat(Texts.of(Language.RU).get("list.hintCorrect"))
                .isEqualTo("Чтобы исправить счёт, нажмите номер раунда.");
        assertThat(Texts.of(Language.EN).get("list.hintCorrect"))
                .isEqualTo("To correct a score, press the round number.");
        assertThat(Texts.of(Language.ES).get("list.hintCorrect"))
                .isEqualTo("Para corregir un resultado, pulsa el número de la ronda.");

        assertThat(Texts.of(Language.RU).get("answer.scoreCorrected")).isEqualTo("Счёт исправлен");
        assertThat(Texts.of(Language.EN).get("answer.scoreCorrected")).isEqualTo("Score corrected");
        assertThat(Texts.of(Language.ES).get("answer.scoreCorrected")).isEqualTo("Resultado corregido");

        for (Language language : Language.values()) {
            assertThat(Texts.of(language).get("button.editRound", 7)).isEqualTo("✏️ 7");
        }
        for (Language language : Language.values()) {
            assertThat(Texts.of(language).get("error.correctNoRound", 3)).isNotBlank();
            assertThat(Texts.of(language).get("error.correctRoundIncomplete", 3)).isNotBlank();
        }
        assertThat(Texts.of(Language.EN).get("error.correctRoundIncomplete", 3))
                .doesNotContainPattern("[\\u0400-\\u04FF]");
        assertThat(Texts.of(Language.ES).get("error.correctRoundIncomplete", 3))
                .doesNotContainPattern("[\\u0400-\\u04FF]");
    }

    @Test
    void answersAreAtMostTwoHundredCharactersOnAllLanguages() throws IOException {
        Properties ru = messages("ru");
        List<String> keys = ru.stringPropertyNames().stream()
                .filter(key -> key.startsWith("answer.") || key.startsWith("error.")
                        || key.startsWith("points.hint"))
                .sorted()
                .toList();
        assertThat(keys).contains("answer.notOwner", "answer.stale");

        for (Language language : Language.values()) {
            Texts texts = Texts.of(language);
            for (String key : keys) {
                assertThat(texts.get(key, 0, 0, 0, 0, 0))
                        .as("%s:%s", language, key).hasSizeLessThanOrEqualTo(200);
            }
        }
    }

    private static Properties messages(String code) throws IOException {
        try (InputStream in = TextsTest.class.getResourceAsStream("/i18n/messages_" + code + ".properties")) {
            assertThat(in).as("messages_%s.properties in classes", code).isNotNull();
            Properties properties = new Properties();
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
            return properties;
        }
    }

    private static Set<String> plainKeys(Properties messages) {
        Set<String> keys = new TreeSet<>();
        for (String key : messages.stringPropertyNames()) {
            if (!key.matches(".*\\.(one|few|many)$")) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static Set<String> baseKeys(Properties messages) {
        Set<String> keys = new TreeSet<>();
        for (String key : messages.stringPropertyNames()) {
            keys.add(key.replaceAll("\\.(one|few|many)$", ""));
        }
        return keys;
    }

    private static Set<String> pluralFamilies(Properties messages) {
        Set<String> families = new TreeSet<>();
        for (String key : messages.stringPropertyNames()) {
            if (key.matches(".*\\.(one|few|many)$")) {
                families.add(key.replaceAll("\\.(one|few|many)$", ""));
            }
        }
        return families;
    }

    private static List<String> placeholders(String value) {
        List<String> found = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\{(\\d+)}").matcher(value);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    private static Texts texts(String content) {
        return Texts.load(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] resourceBytes() throws IOException {
        try (InputStream in = TextsTest.class.getResourceAsStream("/i18n/messages_ru.properties")) {
            assertThat(in).as("messages_ru.properties in classes").isNotNull();
            return in.readAllBytes();
        }
    }
}
