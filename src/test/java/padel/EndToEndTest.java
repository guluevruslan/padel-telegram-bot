package padel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import padel.bot.BotController;
import padel.bot.Button;
import padel.bot.CallbackData;
import padel.bot.FakeGateway;
import padel.bot.Screen;
import padel.bot.Screens;
import padel.domain.Match;
import padel.domain.Round;
import padel.domain.Tournament;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.Phase;
import padel.storage.SqliteSessionRepository;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class EndToEndTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final long CHAT = 500L;
    private static final long OWNER = 7L;

    @TempDir
    Path tempDir;

    private SqliteSessionRepository sessions;
    private FakeGateway gateway;
    private BotController controller;
    private int presses;

    @Test
    void americanoTotal21FourPlayersThreeRoundsToResults() {
        connect();
        createTournament("Американо", "В сумме N очков", "21", "1",
                "Анна\nБорис\nВера\nГлеб");

        String[] firstPairPoints = {"11", "7", "21"};
        for (int round = 1; round <= 3; round++) {
            assertThat(gateway.lastScreen().text()).startsWith("Раунд " + round + " из 3");
            press("✏️ Корт 1");
            press(firstPairPoints[round - 1]);
            int first = Integer.parseInt(firstPairPoints[round - 1]);
            assertThat(gateway.lastScreen().text())
                    .startsWith("Раунд " + round + " из 3")
                    .contains("Счёт: " + first + ":" + (21 - first));
            if (round < 3) {
                press("➡️ Следующий раунд");
            }
        }

        assertThat(buttonTexts(gateway.lastScreen()))
                .containsExactly("✏️ Корт 1", "📊 Таблица", "📜 Сыгранные", "🏆 Итоги");
        press("✏️ Корт 1");
        press("5");
        assertThat(gateway.lastScreen().text()).contains("Счёт: 5:16");

        press("🏆 Итоги");
        Screen results = gateway.lastScreen();
        assertThat(results.text()).startsWith("🏆 Турнир завершён");
        assertThat(tablePoints(results)).containsOnlyKeys("Анна", "Борис", "Вера", "Глеб");
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.FINISHED));
    }

    @Test
    void americanoRaceTo16FivePlayersEachRestedOnceWithZeroPoints() {
        connect();
        List<String> players = List.of("Олег", "Павел", "Рита", "Соня", "Тимур");
        createTournament("Американо", "До N очков", "16", "1", String.join("\n", players));

        Map<String, Integer> expectedPoints = new LinkedHashMap<>();
        for (String player : players) {
            expectedPoints.put(player, 0);
        }
        List<String> rested = new ArrayList<>();
        int[] firstPairPoints = {14, 16, 0, 16, 9};
        int[] secondPairPoints = {0, 5, 0, 7, 0};

        for (int round = 1; round <= 5; round++) {
            Screen roundScreen = gateway.lastScreen();
            assertThat(roundScreen.text()).startsWith("Раунд " + round + " из 5");
            rested.addAll(restingPlayers(roundScreen));

            press("✏️ Корт 1");
            List<String> pairs = pairsOnScoreScreen(gateway.lastScreen());
            List<String> firstPair = splitPair(pairs.get(0));
            List<String> secondPair = splitPair(pairs.get(1));
            int first = firstPairPoints[round - 1];
            press(String.valueOf(first));
            int second;
            if (first == 16) {
                second = secondPairPoints[round - 1];
                press(String.valueOf(second));
                for (String player : firstPair) {
                    expectedPoints.merge(player, 16, Integer::sum);
                }
            } else {
                second = 16;
                for (String player : firstPair) {
                    expectedPoints.merge(player, first, Integer::sum);
                }
            }
            for (String player : secondPair) {
                expectedPoints.merge(player, second, Integer::sum);
            }
            assertThat(gateway.lastScreen().text())
                    .contains("Счёт: " + first + ":" + second);

            if (round < 5) {
                press("➡️ Следующий раунд");
            }
        }

        assertThat(rested)
                .hasSize(5)
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(players);

        press("🏆 Итоги");
        assertThat(tablePoints(gateway.lastScreen())).isEqualTo(expectedPoints);
    }

    @Test
    void mexicanoNinePlayersTwoCourtsFourRoundsFinishByButton() {
        connect();
        List<String> players = List.of(
                "Анна", "Борис", "Вера", "Глеб", "Дарья", "Егор", "Жанна", "Игорь", "Юля");
        createTournament("Мексикано", "В сумме N очков", "21", "2", String.join("\n", players));

        int rounds = 4;
        int points = 21;
        String[][] courtPoints = {{"11", "13"}, {"5", "19"}, {"21", "3"}, {"9", "15"}};
        Map<String, int[]> stats = new LinkedHashMap<>();
        for (String player : players) {
            stats.put(player, new int[4]);
        }

        for (int round = 1; round <= rounds; round++) {
            assertThat(gateway.lastScreen().text()).startsWith("Раунд " + round + "\n");
            for (int court = 1; court <= 2; court++) {
                String value = courtPoints[round - 1][court - 1];
                press("✏️ Корт " + court);
                List<String> pairs = pairsOnScoreScreen(gateway.lastScreen());
                List<String> first = splitPair(pairs.get(0));
                List<String> second = splitPair(pairs.get(1));
                int firstPoints = Integer.parseInt(value);
                int secondPoints = points - firstPoints;
                addMatch(stats, first, firstPoints, secondPoints);
                addMatch(stats, second, secondPoints, firstPoints);
                press(value);
                assertThat(gateway.lastScreen().text())
                        .contains("Счёт: " + value + ":" + secondPoints);
            }
            if (round < rounds) {
                press("➡️ Следующий раунд");
            }
        }

        press("🏁 Завершить турнир");
        press("✅ Да");
        Screen results = gateway.lastScreen();
        assertThat(results.text()).startsWith("🏆 Турнир завершён");
        List<MexicanoRow> rows = mexicanoRows(results);

        assertThat(rows).extracting(MexicanoRow::name)
                .containsExactlyElementsOf(expectedOrder(players, stats));
        for (MexicanoRow row : rows) {
            int[] own = stats.get(row.name());
            assertThat(row.points()).as("points %s", row.name()).isEqualTo(own[0]);
            assertThat(row.played()).as("played %s", row.name()).isEqualTo(own[1]);
            assertThat(row.average()).as("average %s", row.name())
                    .isEqualTo(expectedAverage(own[0], own[1]));
        }
        assertThat(rows).extracting(MexicanoRow::name).doesNotHaveDuplicates();

        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.FINISHED));
    }

    @Test
    void mexicanoTwoCourtsEarlyFinishCountsOnlyEnteredScore() {
        connect();
        List<String> players = List.of(
                "Анна", "Борис", "Вера", "Глеб", "Дарья", "Егор", "Жанна", "Игорь");
        createTournament("Мексикано", "В сумме N очков", "21", "2", String.join("\n", players));

        press("✏️ Корт 2");
        List<String> pairs = pairsOnScoreScreen(gateway.lastScreen());
        List<String> first = splitPair(pairs.get(0));
        List<String> second = splitPair(pairs.get(1));
        press("11");
        assertThat(gateway.lastScreen().text()).contains("Счёт: 11:10");

        press("🏁 Завершить турнир");
        assertThat(gateway.lastScreen().text()).isEqualTo(
                "Завершить турнир? Введённые счета раунда 1 будут учтены."
                        + "\n\nБез счёта, не учитываются: корт 1");
        press("✅ Да");

        assertThat(gateway.photos()).hasSize(1);
        assertThat(readPng(gateway.photos().get(0).png()).getWidth()).isPositive();

        Screen results = gateway.lastScreen();
        assertThat(results.text()).startsWith("🏆 Турнир завершён");
        List<MexicanoRow> rows = mexicanoRows(results);

        Map<String, int[]> stats = new LinkedHashMap<>();
        for (String player : players) {
            stats.put(player, new int[4]);
        }
        addMatch(stats, first, 11, 10);
        addMatch(stats, second, 10, 11);

        assertThat(rows).extracting(MexicanoRow::name)
                .containsExactlyElementsOf(expectedOrder(players, stats));
        for (MexicanoRow row : rows) {
            int[] own = stats.get(row.name());
            assertThat(row.points()).as("points %s", row.name()).isEqualTo(own[0]);
            assertThat(row.played()).as("played %s", row.name()).isEqualTo(own[1]);
            assertThat(row.average()).as("average %s", row.name())
                    .isEqualTo(expectedAverage(own[0], own[1]));
        }

        List<String> unscored = players.stream()
                .filter(player -> !first.contains(player) && !second.contains(player))
                .toList();
        assertThat(unscored).hasSize(4);
        for (String player : unscored) {
            MexicanoRow row = rows.stream().filter(r -> r.name().equals(player)).findFirst().orElseThrow();
            assertThat(row.played()).as("played %s", player).isZero();
            assertThat(row.points()).as("points %s", player).isZero();
            assertThat(row.average()).as("average %s", player).isEqualTo("—");
        }

        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.FINISHED));
    }

    @Test
    void fullTournamentInEnglishFromFirstStartToNewTournament() {
        connect();
        gateway.photoSucceeds();
        sendText("/start");
        assertThat(gateway.lastScreen().text())
                .isEqualTo("Выберите язык / Choose language / Elige idioma");
        press("🇬🇧 English");

        press("Americano");
        press("N points in total");
        press("21");
        press("1");
        sendText("John\nMary\nAnna\nBob");
        press("▶️ Start");
        assertThat(gateway.lastScreen().text())
                .startsWith("Round 1 of 3")
                .contains("Court 1", "Score: not entered");

        String[] firstPairPoints = {"11", "7", "21"};
        for (int round = 1; round <= 3; round++) {
            assertThat(gateway.lastScreen().text()).startsWith("Round " + round + " of 3");
            press("✏️ Court 1");
            press(firstPairPoints[round - 1]);
            int first = Integer.parseInt(firstPairPoints[round - 1]);
            assertThat(gateway.lastScreen().text())
                    .startsWith("Round " + round + " of 3")
                    .contains("Score: " + first + ":" + (21 - first));
            if (round < 3) {
                press("➡️ Next round");
            }
        }

        assertThat(buttonTexts(gateway.lastScreen()))
                .containsExactly("✏️ Court 1", "📊 Standings", "📜 Played", "🏆 Results");
        press("🏆 Results");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(Texts.of(Language.EN)));
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> {
                    assertThat(session.phase()).isEqualTo(Phase.FINISHED);
                    assertThat(session.language()).isEqualTo(Language.EN);
                });
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.photos().get(0).caption().text())
                .startsWith("🏆 Tournament finished! Winner: ");

        press(gateway.photos().get(0).caption(), "🎾 New tournament");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.EN)));
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.CHOOSE_MODE));

        assertNoCyrillicOutsideLanguageScreen();
    }

    @Test
    void fullTournamentInSpanishFromFirstStartToNewTournament() {
        connect();
        gateway.photoSucceeds();
        sendText("/start");
        press("🇪🇸 Español");
        assertThat(gateway.lastScreen().text()).isEqualTo("Elige el modo del torneo.");

        press("Mexicano");
        press("A N puntos");
        press("16");
        press("1");
        sendText("Juan\nLuis\nAna\nPedro");
        press("▶️ Empezar");
        assertThat(gateway.lastScreen().text())
                .startsWith("Ronda 1\n")
                .contains("Pista 1", "Marcador: sin registrar");

        press("✏️ Pista 1");
        press("11");
        assertThat(gateway.lastScreen().text()).contains("Marcador: 11:16");

        press("🏁 Terminar torneo");
        assertThat(gateway.lastScreen().text()).isEqualTo("¿Terminar el torneo?");
        press("✅ Sí");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(Texts.of(Language.ES)));
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> {
                    assertThat(session.phase()).isEqualTo(Phase.FINISHED);
                    assertThat(session.language()).isEqualTo(Language.ES);
                });
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.photos().get(0).caption().text())
                .startsWith("🏆 ¡Torneo terminado! Ganador: ");

        press(gateway.photos().get(0).caption(), "🎾 Torneo nuevo");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.ES)));
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.CHOOSE_MODE));

        assertNoCyrillicOutsideLanguageScreen();
    }

    private void assertNoCyrillicOutsideLanguageScreen() {
        List<Screen> screens = new ArrayList<>();
        gateway.sent().forEach(sent -> screens.add(sent.screen()));
        gateway.edited().forEach(edited -> screens.add(edited.screen()));
        gateway.photos().forEach(photo -> screens.add(photo.caption()));
        for (Screen screen : screens) {
            if (isLanguageScreen(screen)) {
                continue;
            }
            assertThat(screen.text())
                    .as("Cyrillic in screen:\n%s", screen.text())
                    .doesNotContainPattern("[\\u0400-\\u04FF]");
            for (List<Button> row : screen.rows()) {
                for (Button button : row) {
                    assertThat(button.text())
                            .as("Cyrillic in button «%s»", button.text())
                            .doesNotContainPattern("[\\u0400-\\u04FF]");
                }
            }
        }
        for (String answer : gateway.answers()) {
            if (answer != null) {
                assertThat(answer)
                        .as("Cyrillic in answer «%s»", answer)
                        .doesNotContainPattern("[\\u0400-\\u04FF]");
            }
        }
    }

    private static boolean isLanguageScreen(Screen screen) {
        return screen.text().equals("Выберите язык / Choose language / Elige idioma");
    }

    private static void addMatch(Map<String, int[]> stats, List<String> pair, int own, int opponent) {
        for (String player : pair) {
            int[] ownStats = stats.get(player);
            ownStats[0] += own;
            ownStats[1]++;
            ownStats[2] += own > opponent ? 1 : 0;
            ownStats[3] += own - opponent;
        }
    }

    private static String expectedAverage(int points, int played) {
        if (played == 0) {
            return "—";
        }
        double rounded = Math.round(points * 10.0 / played) / 10.0;
        return String.format(java.util.Locale.ROOT, "%.1f", rounded).replace('.', ',');
    }

    private static List<String> expectedOrder(List<String> players, Map<String, int[]> stats) {
        List<String> order = new ArrayList<>(players);
        order.sort((a, b) -> {
            int[] x = stats.get(a);
            int[] y = stats.get(b);
            if (x[1] == 0 || y[1] == 0) {
                if (x[1] != y[1]) {
                    return x[1] == 0 ? 1 : -1;
                }
                return Integer.compare(players.indexOf(a), players.indexOf(b));
            }
            int cmp = Long.compare((long) y[0] * x[1], (long) x[0] * y[1]);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare((long) y[2] * x[1], (long) x[2] * y[1]);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Long.compare((long) y[3] * x[1], (long) x[3] * y[1]);
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(players.indexOf(a), players.indexOf(b));
        });
        return order;
    }

    private record MexicanoRow(String name, String average, int points, int played, int diff) {
    }

    private static List<MexicanoRow> mexicanoRows(Screen screen) {
        List<MexicanoRow> rows = new ArrayList<>();
        for (String line : lines(screen)) {
            int separator = line.indexOf(" · ");
            int nameStart = line.indexOf(' ') + 1;
            if (separator < 0 || nameStart <= 0) {
                continue;
            }
            String name = line.substring(nameStart, separator);
            String rest = line.substring(separator + 3);
            int open = rest.indexOf(" (");
            assertThat(open).as("table row «%s»", line).isGreaterThan(0);
            String average = rest.substring(0, open);
            String inside = rest.substring(open + 2, rest.length() - 1);
            if (inside.equals("ещё не играл")) {
                rows.add(new MexicanoRow(name, average, 0, 0, 0));
                continue;
            }
            String[] parts = inside.split(", ");
            String[] pointsPlayed = parts[0].split(" за ");
            assertThat(pointsPlayed).as("table row «%s»", line).hasSize(2);
            rows.add(new MexicanoRow(name, average,
                    Integer.parseInt(pointsPlayed[0]),
                    Integer.parseInt(pointsPlayed[1]),
                    Integer.parseInt(parts[1].replace("+", "").replace("−", "-"))));
        }
        assertThat(rows).as("table on screen:\n%s", screen.text()).isNotEmpty();
        return rows;
    }

    @Test
    void finishSendsResultsPhotoAndNewTournamentWorks() {
        connect();
        gateway.photoSucceeds();
        createTournament("Мексикано", "В сумме N очков", "21", "1",
                "Анна\nБорис\nВера\nГлеб");

        press("✏️ Корт 1");
        press("11");
        press("🏁 Завершить турнир");
        press("✅ Да");

        assertThat(gateway.photos()).hasSize(1);
        FakeGateway.Photo photo = gateway.photos().get(0);
        assertThat(photo.chatId()).isEqualTo(CHAT);
        BufferedImage image = readPng(photo.png());
        assertThat(image.getWidth()).isPositive();
        assertThat(image.getHeight()).isPositive();
        assertThat(photo.caption().text()).startsWith("🏆 Турнир завершён! Победитель — ");
        assertThat(button(photo.caption(), "🎾 Новый турнир").data())
                .isEqualTo(CallbackData.newTournament());

        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));
        assertThat(gateway.lastScreen().text()).isEqualTo("🏁 Турнир завершён");
        assertThat(gateway.lastScreen().rows()).isEmpty();
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.FINISHED));

        press(photo.caption(), "🎾 Новый турнир");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.CHOOSE_MODE));
    }

    @Test
    void historyListOpensByButtonAndFinishSendsPagesAsMessages() {
        connect();
        gateway.photoSucceeds();
        createTournament("Американо", "В сумме N очков", "21", "1",
                "Анна\nБорис\nВера\nГлеб");

        press("✏️ Корт 1");
        press("11");
        assertThat(buttonTexts(gateway.lastScreen())).contains("📜 Сыгранные");

        press("📜 Сыгранные");
        Screen history = gateway.lastScreen();
        assertThat(history.text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("11:10")
                .contains("Чтобы исправить счёт, нажмите номер раунда.")
                .doesNotContain(" из ");
        assertThat(history.rows()).hasSize(2);
        assertThat(buttonTexts(history)).containsExactly("✏️ 1", "↩️ К раунду");

        press("↩️ К раунду");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 1 из 3");

        press("➡️ Следующий раунд");
        press("✏️ Корт 1");
        press("7");
        press("➡️ Следующий раунд");
        press("✏️ Корт 1");
        press("21");
        int sentBefore = gateway.sent().size();

        press("🏆 Итоги");

        List<Screen> sent = gateway.sent().subList(sentBefore, gateway.sent().size()).stream()
                .map(FakeGateway.Sent::screen)
                .toList();
        assertThat(sent).hasSize(1);
        assertThat(sent.get(0).rows()).isEmpty();
        assertThat(sent.get(0).forceReply()).isFalse();
        assertThat(sent.get(0).text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("Раунд 2", "Раунд 3", "11:10", "7:14", "21:0");
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));
    }

    @Test
    void americanoCorrectsRoundOneAfterRoundTwoStartsAndResultsCountIt() {
        connect();
        List<String> players = List.of("Анна", "Борис", "Вера", "Глеб");
        createTournament("Американо", "В сумме N очков", "21", "1", String.join("\n", players));
        Map<String, Integer> points = new LinkedHashMap<>();
        for (String player : players) {
            points.put(player, 0);
        }

        press("✏️ Корт 1");
        List<String> firstPair1 = splitPair(pairsOnScoreScreen(gateway.lastScreen()).get(0));
        List<String> secondPair1 = splitPair(pairsOnScoreScreen(gateway.lastScreen()).get(1));
        press("11");
        assertThat(gateway.lastScreen().text()).contains("Счёт: 11:10");
        press("➡️ Следующий раунд");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 2 из 3");

        press("📜 Сыгранные");
        Screen history = gateway.lastScreen();
        assertThat(history.text()).contains("11:10");
        assertThat(buttonTexts(history)).containsExactly("✏️ 1", "↩️ К раунду");
        press("✏️ 1");
        assertThat(gateway.lastScreen().text()).contains("Введите очки пары");
        assertThat(pressAnswer(gateway.lastScreen(), "21")).isEqualTo("Счёт исправлен");
        assertThat(gateway.lastScreen().text())
                .startsWith("📜 Сыгранные раунды")
                .contains("21:0")
                .doesNotContain("11:10");
        for (String player : firstPair1) {
            points.merge(player, 21, Integer::sum);
        }
        for (String player : secondPair1) {
            points.merge(player, 0, Integer::sum);
        }

        press("↩️ К раунду");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 2 из 3");

        press("✏️ Корт 1");
        List<String> firstPair2 = splitPair(pairsOnScoreScreen(gateway.lastScreen()).get(0));
        List<String> secondPair2 = splitPair(pairsOnScoreScreen(gateway.lastScreen()).get(1));
        press("7");
        for (String player : firstPair2) {
            points.merge(player, 7, Integer::sum);
        }
        for (String player : secondPair2) {
            points.merge(player, 14, Integer::sum);
        }
        press("➡️ Следующий раунд");

        press("✏️ Корт 1");
        List<String> firstPair3 = splitPair(pairsOnScoreScreen(gateway.lastScreen()).get(0));
        List<String> secondPair3 = splitPair(pairsOnScoreScreen(gateway.lastScreen()).get(1));
        press("21");
        for (String player : firstPair3) {
            points.merge(player, 21, Integer::sum);
        }
        for (String player : secondPair3) {
            points.merge(player, 0, Integer::sum);
        }
        assertThat(buttonTexts(gateway.lastScreen())).contains("🏆 Итоги");

        press("🏆 Итоги");
        Screen results = gateway.lastScreen();
        assertThat(results.text()).startsWith("🏆 Турнир завершён");
        assertThat(tablePoints(results)).isEqualTo(points);
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.FINISHED));
    }

    @Test
    void restartMidRoundContinuesTournamentOnSameFile() {
        connect();
        createTournament("Мексикано", "В сумме N очков", "21", "2",
                "Анна\nБорис\nВера\nГлеб\nДарья\nЕгор\nЖанна\nИгорь");

        press("✏️ Корт 1");
        press("11");
        Screen midRound = gateway.lastScreen();
        assertThat(midRound.text())
                .contains("Раунд 1\n")
                .contains("Счёт: 11:10")
                .contains("Счёт: не введён");

        connect();
        press(midRound, "✏️ Корт 2");
        press("9");
        assertThat(gateway.lastScreen().text())
                .contains("Счёт: 11:10")
                .contains("Счёт: 9:12");

        press("➡️ Следующий раунд");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 2\n");
        assertThat(sessions.find(CHAT)).hasValueSatisfying(session -> {
            assertThat(session.phase()).isEqualTo(Phase.PLAYING);
            assertThat(session.tournament().rounds()).hasSize(2);
            assertThat(session.tournament().players()).hasSize(8);
        });
    }

    @Test
    void americanoFivePlayersPicksOutOfOrderReachesResults() {
        connect();
        List<String> players = List.of("Олег", "Павел", "Рита", "Соня", "Тимур");
        createTournament("Американо", "В сумме N очков", "21", "1", String.join("\n", players));

        Map<String, Integer> points = new LinkedHashMap<>();
        Map<String, Integer> matches = new LinkedHashMap<>();
        Map<String, Integer> partners = new LinkedHashMap<>();
        Map<String, Integer> rested = new LinkedHashMap<>();
        for (String player : players) {
            points.put(player, 0);
            matches.put(player, 0);
            rested.put(player, 0);
        }
        int[] firstPairPoints = {11, 7, 14, 3, 21};

        enterRoundScore(gateway.lastScreen(), firstPairPoints[0], points, matches, partners, rested);
        press("📅 Будущие");
        press("▶️ 4");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 2 из 5");

        press("📅 Будущие");
        press("▶️ 5");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 2 из 5");

        List<String> orderBefore = scheduleCompositions(session().tournament());
        Screen screenBeforeRestart = gateway.lastScreen();
        connect();
        assertThat(scheduleCompositions(session().tournament())).isEqualTo(orderBefore);

        enterRoundScore(screenBeforeRestart, firstPairPoints[1], points, matches, partners, rested);
        press("📅 Будущие");
        press("▶️ 4");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 3 из 5");

        enterRoundScore(gateway.lastScreen(), firstPairPoints[2], points, matches, partners, rested);
        press("📅 Будущие");
        press("▶️ 5");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 4 из 5");

        enterRoundScore(gateway.lastScreen(), firstPairPoints[3], points, matches, partners, rested);
        press("📅 Будущие");
        press("▶️ 5");
        assertThat(gateway.lastScreen().text()).startsWith("Раунд 5 из 5");

        enterRoundScore(gateway.lastScreen(), firstPairPoints[4], points, matches, partners, rested);
        assertThat(buttonTexts(gateway.lastScreen())).contains("🏆 Итоги");
        press("🏆 Итоги");

        Screen results = gateway.lastScreen();
        assertThat(results.text()).startsWith("🏆 Турнир завершён");

        assertThat(matches).allSatisfy((player, count) ->
                assertThat(count).as("played %s", player).isEqualTo(4));
        assertThat(partners).hasSize(10);
        assertThat(partners).allSatisfy((pair, count) ->
                assertThat(count).as("pair %s", pair).isEqualTo(1));
        assertThat(rested).allSatisfy((player, count) ->
                assertThat(count).as("rest %s", player).isEqualTo(1));
        assertThat(tablePoints(results)).isEqualTo(points);
        assertThat(sessions.find(CHAT))
                .hasValueSatisfying(session -> assertThat(session.phase()).isEqualTo(Phase.FINISHED));
    }

    private void enterRoundScore(Screen roundScreen, int firstPoints,
            Map<String, Integer> points, Map<String, Integer> matches,
            Map<String, Integer> partners, Map<String, Integer> rested) {
        for (String player : restingPlayers(roundScreen)) {
            rested.merge(player, 1, Integer::sum);
        }
        press(roundScreen, "✏️ Корт 1");
        List<String> pairs = pairsOnScoreScreen(gateway.lastScreen());
        List<String> first = splitPair(pairs.get(0));
        List<String> second = splitPair(pairs.get(1));
        press(String.valueOf(firstPoints));
        int secondPoints = 21 - firstPoints;
        for (String player : first) {
            points.merge(player, firstPoints, Integer::sum);
            matches.merge(player, 1, Integer::sum);
        }
        for (String player : second) {
            points.merge(player, secondPoints, Integer::sum);
            matches.merge(player, 1, Integer::sum);
        }
        partners.merge(pairKey(first), 1, Integer::sum);
        partners.merge(pairKey(second), 1, Integer::sum);
    }

    private static String pairKey(List<String> pair) {
        String a = pair.get(0);
        String b = pair.get(1);
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    private static List<String> scheduleCompositions(Tournament tournament) {
        List<String> compositions = new ArrayList<>();
        for (Round round : tournament.schedule()) {
            StringBuilder text = new StringBuilder();
            for (Match match : round.matches()) {
                text.append(match.court()).append(':')
                        .append(match.first().a().id()).append(',').append(match.first().b().id())
                        .append('-')
                        .append(match.second().a().id()).append(',').append(match.second().b().id())
                        .append(';');
            }
            text.append('|');
            for (padel.domain.Player player : round.resting()) {
                text.append(player.id()).append(',');
            }
            compositions.add(text.toString());
        }
        return compositions;
    }

    private void connect() {
        sessions = new SqliteSessionRepository(tempDir.resolve("padel.db"));
        gateway = new FakeGateway();
        controller = new BotController(sessions, gateway, new Random(42));
        presses = 0;
    }

    private padel.session.ChatSession session() {
        return sessions.find(CHAT).orElseThrow();
    }

    private void createTournament(String mode, String scoring, String points, String courts, String names) {
        sendText("/start");
        press("🇷🇺 Русский");
        press(mode);
        press(scoring);
        press(points);
        press(courts);
        sendText(names);
        press("▶️ Начать");
    }

    private void sendText(String text) {
        int before = gateway.answered().size();
        controller.onText(CHAT, OWNER, text);
        assertThat(gateway.answered()).hasSize(before);
    }

    private void press(String text) {
        press(gateway.lastScreen(), text);
    }

    private void press(Screen screen, String text) {
        Button button = button(screen, text);
        int before = gateway.answered().size();
        String callbackId = "cb" + ++presses;
        controller.onCallback(CHAT, OWNER, presses, callbackId, button.data());
        assertThat(gateway.answered()).hasSize(before + 1);
        FakeGateway.Answered answered = gateway.answered().get(before);
        assertThat(answered.callbackId()).isEqualTo(callbackId);
        assertThat(answered.text()).as("answer to «%s»", text).isNull();
    }

    private String pressAnswer(Screen screen, String text) {
        Button button = button(screen, text);
        int before = gateway.answered().size();
        String callbackId = "cb" + ++presses;
        controller.onCallback(CHAT, OWNER, presses, callbackId, button.data());
        assertThat(gateway.answered()).hasSize(before + 1);
        FakeGateway.Answered answered = gateway.answered().get(before);
        assertThat(answered.callbackId()).isEqualTo(callbackId);
        return answered.text();
    }

    private static Button button(Screen screen, String text) {
        List<Button> found = new ArrayList<>();
        for (List<Button> row : screen.rows()) {
            for (Button button : row) {
                if (button.text().equals(text)) {
                    found.add(button);
                }
            }
        }
        assertThat(found).as("button «%s» on screen:\n%s", text, screen.text()).hasSize(1);
        return found.get(0);
    }

    private static List<String> buttonTexts(Screen screen) {
        List<String> texts = new ArrayList<>();
        for (List<Button> row : screen.rows()) {
            for (Button button : row) {
                texts.add(button.text());
            }
        }
        return texts;
    }

    private static List<String> restingPlayers(Screen screen) {
        for (String line : lines(screen)) {
            if (line.startsWith("Отдыхают: ")) {
                return List.of(line.substring("Отдыхают: ".length()).split(", "));
            }
        }
        return List.of();
    }

    private static List<String> pairsOnScoreScreen(Screen screen) {
        for (String line : lines(screen)) {
            if (line.contains(" — ")) {
                String[] pairs = line.split(" — ");
                assertThat(pairs).hasSize(2);
                return List.of(pairs);
            }
        }
        throw new AssertionError("screen has no pair row:\n" + screen.text());
    }

    private static List<String> splitPair(String pair) {
        return List.of(pair.split(" \\+ "));
    }

    private static Map<String, Integer> tablePoints(Screen screen) {
        Map<String, Integer> points = new LinkedHashMap<>();
        for (String line : lines(screen)) {
            int nameStart = line.indexOf(' ') + 1;
            int separator = line.indexOf(" · ");
            if (nameStart <= 0 || separator < 0) {
                continue;
            }
            String rest = line.substring(separator + 3);
            int open = rest.indexOf(" (");
            assertThat(open).as("table row «%s»", line).isGreaterThan(0);
            String name = line.substring(nameStart, separator);
            points.put(name, Integer.parseInt(rest.substring(0, open)));
        }
        assertThat(points).as("table on screen:\n%s", screen.text()).isNotEmpty();
        return points;
    }

    private static String[] lines(Screen screen) {
        return screen.text().split("\n");
    }

    private static BufferedImage readPng(byte[] png) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            assertThat(image).as("PNG is readable via ImageIO").isNotNull();
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
