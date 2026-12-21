package padel.bot;

import org.junit.jupiter.api.Test;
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

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoundListsTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final Player IVAN = new Player(0, "Иван");
    private static final Player PETR = new Player(1, "Пётр");
    private static final Player SASHA = new Player(2, "Саша");
    private static final Player MISHA = new Player(3, "Миша");
    private static final Player OLEG = new Player(4, "Олег");
    private static final Player ANTON = new Player(5, "Антон");
    private static final Player MAXIM = new Player(6, "Максим");
    private static final Player DIMA = new Player(7, "Дима");
    private static final Player KOLYA = new Player(8, "Коля");

    private static final List<Player> FIVE = List.of(IVAN, PETR, SASHA, MISHA, OLEG);
    private static final List<Player> NINE =
            List.of(IVAN, PETR, SASHA, MISHA, OLEG, ANTON, MAXIM, DIMA, KOLYA);

    private static Match match(int court, Player a, Player b, Player c, Player d, Score score) {
        return new Match(court, new Pair(a, b), new Pair(c, d), score);
    }

    private static Tournament tournament(int courts, List<Player> players, List<Round> rounds) {
        return new Tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                courts, players, List.of(), rounds, false);
    }

    private static List<Player> fourPlayers() {
        return List.of(IVAN, PETR, SASHA, MISHA);
    }

    private static List<Player> eightPlayers() {
        return List.of(IVAN, PETR, SASHA, MISHA, OLEG, ANTON, MAXIM, DIMA);
    }

    private static Tournament rounds(int count) {
        List<Round> rounds = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            rounds.add(new Round(number,
                    List.of(match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10))),
                    List.of()));
        }
        return tournament(1, fourPlayers(), rounds);
    }

    private static List<String> buttonTexts(Screen screen) {
        List<String> texts = new ArrayList<>();
        screen.rows().forEach(row -> row.forEach(button -> texts.add(button.text())));
        return texts;
    }

    private static List<String> buttonData(Screen screen) {
        List<String> data = new ArrayList<>();
        screen.rows().forEach(row -> row.forEach(button -> data.add(button.data())));
        return data;
    }

    private static List<String> covered(String text, List<TextStyle> styles) {
        List<String> fragments = new ArrayList<>();
        for (TextStyle style : styles) {
            assertThat(style.kind()).isEqualTo(TextStyle.Kind.BOLD);
            fragments.add(text.substring(style.offset(), style.offset() + style.length()));
        }
        return fragments;
    }

    private static List<String> covered(Screen screen) {
        return covered(screen.text(), screen.styles());
    }

    private static List<Integer> roundNumbers(String text) {
        List<Integer> numbers = new ArrayList<>();
        for (String line : text.split("\n")) {
            if (line.startsWith("Раунд ")) {
                numbers.add(Integer.parseInt(line.substring("Раунд ".length())));
            }
        }
        return numbers;
    }

    private static void assertPages(List<RoundLists.Page> pages, int rounds) {
        assertThat(pages).isNotEmpty();
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            RoundLists.Page page = pages.get(i);
            assertThat(page.text())
                    .startsWith("📜 Сыгранные раунды (" + (i + 1) + " из " + pages.size() + ")");
            assertThat(page.text().length())
                    .as("characters on page %d", i + 1)
                    .isLessThanOrEqualTo(RoundLists.MAX_PAGE_CHARS);
            assertThat(page.styles().size())
                    .as("styles on page %d", i + 1)
                    .isLessThanOrEqualTo(RoundLists.MAX_PAGE_STYLES);

            List<Integer> onPage = roundNumbers(page.text());
            assertThat(onPage)
                    .as("rounds on page %d", i + 1)
                    .isNotEmpty()
                    .hasSizeLessThanOrEqualTo(RoundLists.MAX_PAGE_ROUNDS);
            assertThat(page.rounds())
                    .as("round numbers of page %d", i + 1)
                    .isEqualTo(onPage);
            numbers.addAll(onPage);
            assertStyles(page, onPage.size());
        }
        assertThat(numbers).containsExactlyElementsOf(range(1, rounds));
    }

    private static void assertStyles(RoundLists.Page page, int roundCount) {
        List<String> expected = new ArrayList<>();
        String[] lines = page.text().split("\n");
        expected.add(lines[0]);
        int matchLines = 0;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isEmpty()) {
                continue;
            }
            if (lines[i].startsWith("Раунд ")) {
                expected.add(lines[i]);
            } else {
                expected.add(lines[i].substring(lines[i].lastIndexOf(", ") + 2));
                matchLines++;
            }
        }
        assertThat(page.styles()).hasSize(expected.size());
        assertThat(covered(page.text(), page.styles())).containsExactlyElementsOf(expected);
        assertThat(matchLines).isGreaterThanOrEqualTo(roundCount);
    }

    private static List<Integer> range(int from, int to) {
        List<Integer> numbers = new ArrayList<>();
        for (int number = from; number <= to; number++) {
            numbers.add(number);
        }
        return numbers;
    }

    private static List<Player> longNamePlayers() {
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            players.add(new Player(i, String.valueOf((char) ('А' + i)).repeat(30)));
        }
        return players;
    }

    private static Tournament longNamesTournament(int courts, int roundCount) {
        List<Player> players = longNamePlayers();
        List<Round> rounds = new ArrayList<>();
        for (int r = 0; r < roundCount; r++) {
            List<Match> matches = new ArrayList<>();
            for (int court = 1; court <= courts; court++) {
                int base = (r * 4 + (court - 1) * 4) % 16;
                matches.add(match(court,
                        players.get(base), players.get(base + 1),
                        players.get(base + 2), players.get(base + 3),
                        new Score(11, 10)));
            }
            rounds.add(new Round(r + 1, matches, List.of()));
        }
        return tournament(courts, players, rounds);
    }

    @Test
    void twoCourtsShowCourtPrefixAndBoldScore() {
        Tournament t = tournament(2, eightPlayers(), List.of(
                new Round(1, List.of(
                        match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10)),
                        match(2, OLEG, ANTON, MAXIM, DIMA, new Score(8, 13))),
                        List.of())));

        Screen screen = RoundLists.historyScreen(TEXTS, RoundLists.historyPages(TEXTS, t), 1);

        assertThat(screen.text()).isEqualTo(
                "📜 Сыгранные раунды"
                        + "\n\nРаунд 1"
                        + "\nКорт 1: Иван + Пётр — Саша + Миша, 11:10"
                        + "\nКорт 2: Олег + Антон — Максим + Дима, 8:13"
                        + "\n\nЧтобы исправить счёт, нажмите номер раунда.");
        assertThat(buttonTexts(screen)).containsExactly("✏️ 1", "↩️ К раунду");
        assertThat(buttonData(screen)).containsExactly(CallbackData.correct(1), CallbackData.back());
        assertThat(covered(screen)).containsExactly(
                "📜 Сыгранные раунды", "Раунд 1", "11:10", "8:13");
        assertThat(screen.forceReply()).isFalse();
    }

    @Test
    void oneCourtOmitsCourtPrefix() {
        Tournament t = tournament(1, fourPlayers(), List.of(
                new Round(1, List.of(match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10))), List.of())));

        Screen screen = RoundLists.historyScreen(TEXTS, RoundLists.historyPages(TEXTS, t), 1);

        assertThat(screen.text()).isEqualTo(
                "📜 Сыгранные раунды\n\nРаунд 1\nИван + Пётр — Саша + Миша, 11:10"
                        + "\n\nЧтобы исправить счёт, нажмите номер раунда.");
        assertThat(covered(screen)).containsExactly(
                "📜 Сыгранные раунды", "Раунд 1", "11:10");
    }

    @Test
    void fourCourtsWithFivePlayersStillOmitsCourtPrefix() {
        Tournament t = tournament(4, List.of(IVAN, PETR, SASHA, MISHA, OLEG), List.of(
                new Round(1, List.of(match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10))), List.of(OLEG))));

        Screen screen = RoundLists.historyScreen(TEXTS, RoundLists.historyPages(TEXTS, t), 1);

        assertThat(screen.text()).isEqualTo(
                "📜 Сыгранные раунды\n\nРаунд 1\nИван + Пётр — Саша + Миша, 11:10"
                        + "\n\nЧтобы исправить счёт, нажмите номер раунда.");
        assertThat(covered(screen)).containsExactly(
                "📜 Сыгранные раунды", "Раунд 1", "11:10");
    }

    @Test
    void incompleteRoundIsNotListedDuringTournament() {
        Tournament t = tournament(2, eightPlayers(), List.of(
                new Round(1, List.of(
                        match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10)),
                        match(2, OLEG, ANTON, MAXIM, DIMA, new Score(8, 13))),
                        List.of()),
                new Round(2, List.of(
                        match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10)),
                        match(2, OLEG, ANTON, MAXIM, DIMA, null)),
                        List.of())));

        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, t);

        assertThat(pages).hasSize(1);
        assertThat(pages.get(0).text())
                .doesNotContain("Раунд 2")
                .contains("Раунд 1");
        assertThat(roundNumbers(pages.get(0).text())).containsExactly(1);
    }

    @Test
    void singlePageHasNoCounterAndOnlyEditAndBackButtons() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, rounds(3));
        Screen screen = RoundLists.historyScreen(TEXTS, pages, 1);

        assertThat(pages).hasSize(1);
        assertThat(screen.text()).doesNotContain(" из ");
        assertThat(buttonTexts(screen)).containsExactly("✏️ 1", "✏️ 2", "✏️ 3", "↩️ К раунду");
        assertThat(buttonData(screen)).containsExactly(
                CallbackData.correct(1), CallbackData.correct(2), CallbackData.correct(3),
                CallbackData.back());
    }

    @Test
    void navButtonsOnFirstMiddleAndLastPages() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, rounds(17));
        assertThat(pages).hasSize(3);
        assertThat(roundNumbers(pages.get(0).text())).containsExactly(1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(roundNumbers(pages.get(1).text())).containsExactly(9, 10, 11, 12, 13, 14, 15, 16);
        assertThat(roundNumbers(pages.get(2).text())).containsExactly(17);

        Screen first = RoundLists.historyScreen(TEXTS, pages, 1);
        assertThat(first.text()).startsWith("📜 Сыгранные раунды (1 из 3)");
        assertThat(first.text()).endsWith("\n\nЧтобы исправить счёт, нажмите номер раунда.");
        assertThat(first.rows()).hasSize(4);
        assertThat(first.rows().get(0)).extracting(Button::text).containsExactly("Позже ➡️");
        assertThat(first.rows().get(1)).extracting(Button::text)
                .containsExactly("✏️ 1", "✏️ 2", "✏️ 3", "✏️ 4");
        assertThat(first.rows().get(2)).extracting(Button::text)
                .containsExactly("✏️ 5", "✏️ 6", "✏️ 7", "✏️ 8");
        assertThat(first.rows().get(1)).extracting(Button::data)
                .containsExactly(CallbackData.correct(1), CallbackData.correct(2),
                        CallbackData.correct(3), CallbackData.correct(4));
        assertThat(first.rows().get(3)).extracting(Button::text).containsExactly("↩️ К раунду");

        Screen middle = RoundLists.historyScreen(TEXTS, pages, 2);
        assertThat(middle.text()).startsWith("📜 Сыгранные раунды (2 из 3)");
        assertThat(middle.rows()).hasSize(4);
        assertThat(middle.rows().get(0)).extracting(Button::text)
                .containsExactly("⬅️ Раньше", "Позже ➡️");
        assertThat(middle.rows().get(0)).extracting(Button::data)
                .containsExactly(CallbackData.history(1), CallbackData.history(3));
        assertThat(middle.rows().get(1)).extracting(Button::text)
                .containsExactly("✏️ 9", "✏️ 10", "✏️ 11", "✏️ 12");
        assertThat(middle.rows().get(2)).extracting(Button::text)
                .containsExactly("✏️ 13", "✏️ 14", "✏️ 15", "✏️ 16");
        assertThat(middle.rows().get(3)).extracting(Button::text).containsExactly("↩️ К раунду");

        Screen last = RoundLists.historyScreen(TEXTS, pages, 3);
        assertThat(last.text()).startsWith("📜 Сыгранные раунды (3 из 3)");
        assertThat(last.rows()).hasSize(3);
        assertThat(last.rows().get(0)).extracting(Button::text).containsExactly("⬅️ Раньше");
        assertThat(last.rows().get(1)).extracting(Button::text).containsExactly("✏️ 17");
        assertThat(last.rows().get(1).get(0).data()).isEqualTo(CallbackData.correct(17));
        List<Button> lastRow = last.rows().get(last.rows().size() - 1);
        assertThat(lastRow).hasSize(1);
        assertThat(lastRow.get(0).text()).isEqualTo("↩️ К раунду");
        assertThat(lastRow.get(0).data()).isEqualTo(CallbackData.back());
    }

    @Test
    void pageOfReturnsPageWithRoundOrFirstPage() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, rounds(17));

        assertThat(RoundLists.pageOf(pages, 1)).isEqualTo(1);
        assertThat(RoundLists.pageOf(pages, 8)).isEqualTo(1);
        assertThat(RoundLists.pageOf(pages, 9)).isEqualTo(2);
        assertThat(RoundLists.pageOf(pages, 17)).isEqualTo(3);
        assertThat(RoundLists.pageOf(pages, 99)).isEqualTo(1);
        assertThat(RoundLists.pageOf(List.of(), 1)).isEqualTo(1);
    }

    @Test
    void screenOfMissingPageThrows() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, rounds(3));

        assertThatThrownBy(() -> RoundLists.historyScreen(TEXTS, pages, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundLists.historyScreen(TEXTS, pages, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundLists.historyScreen(TEXTS, List.of(), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void messagesArePagesWithoutButtons() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, rounds(17));
        List<Screen> messages = RoundLists.historyMessages(pages);

        assertThat(messages).hasSize(pages.size());
        for (int i = 0; i < messages.size(); i++) {
            Screen message = messages.get(i);
            assertThat(message.text()).isEqualTo(pages.get(i).text());
            assertThat(message.styles()).isEqualTo(pages.get(i).styles());
            assertThat(message.rows()).isEmpty();
            assertThat(message.forceReply()).isFalse();
        }
    }

    @Test
    void oneCourtSixtyLongRoundsSplitByRoundCount() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, longNamesTournament(1, 60));

        assertPages(pages, 60);
        assertThat(pages).hasSize(8);
        assertThat(roundNumbers(pages.get(7).text())).containsExactly(57, 58, 59, 60);
    }

    @Test
    void fourCourtsFifteenLongRoundsSplitByCharacters() {
        List<RoundLists.Page> pages = RoundLists.historyPages(TEXTS, longNamesTournament(4, 15));

        assertPages(pages, 15);
        assertThat(pages.size()).isGreaterThan(1);
        for (RoundLists.Page page : pages) {
            assertThat(roundNumbers(page.text())).hasSizeLessThan(8);
        }
    }

    @Test
    void historyButtonDataFitsTelegramLimit() {
        for (int page : List.of(1, 2, 99)) {
            assertThat(CallbackData.history(page).getBytes(java.nio.charset.StandardCharsets.UTF_8).length)
                    .isLessThanOrEqualTo(64);
        }
    }

    private static Tournament americano(int courts, List<Player> players, List<Round> schedule, List<Round> rounds) {
        return new Tournament(Mode.AMERICANO, new Scoring(ScoringType.TOTAL, 21),
                courts, players, schedule, rounds, false);
    }

    private static Round plan(int number, Player rest, Player a, Player b, Player c, Player d) {
        return new Round(number, List.of(match(1, a, b, c, d, null)), List.of(rest));
    }

    private static List<Round> plan5() {
        return List.of(
                plan(1, OLEG, IVAN, PETR, SASHA, MISHA),
                plan(2, MISHA, IVAN, SASHA, PETR, OLEG),
                plan(3, PETR, IVAN, MISHA, SASHA, OLEG),
                plan(4, IVAN, PETR, MISHA, SASHA, OLEG),
                plan(5, MISHA, IVAN, OLEG, PETR, SASHA));
    }

    private static List<Round> plan8() {
        return List.of(
                new Round(1, List.of(
                        match(1, IVAN, PETR, SASHA, MISHA, null),
                        match(2, OLEG, ANTON, MAXIM, DIMA, null)), List.of()),
                new Round(2, List.of(
                        match(1, IVAN, SASHA, OLEG, MAXIM, null),
                        match(2, PETR, MISHA, ANTON, DIMA, null)), List.of()),
                new Round(3, List.of(
                        match(1, IVAN, ANTON, PETR, DIMA, null),
                        match(2, SASHA, MISHA, OLEG, MAXIM, null)), List.of()));
    }

    private static List<Round> plan9() {
        return List.of(
                new Round(1, List.of(
                        match(1, IVAN, PETR, SASHA, MISHA, null),
                        match(2, OLEG, ANTON, MAXIM, DIMA, null)), List.of(KOLYA)),
                new Round(2, List.of(
                        match(1, IVAN, ANTON, SASHA, OLEG, null),
                        match(2, PETR, MISHA, MAXIM, KOLYA, null)), List.of(DIMA)),
                new Round(3, List.of(
                        match(1, IVAN, MAXIM, MISHA, OLEG, null),
                        match(2, PETR, SASHA, ANTON, KOLYA, null)), List.of(DIMA)));
    }

    private static Round withScore(Round round, Score score) {
        List<Match> matches = new ArrayList<>();
        for (Match match : round.matches()) {
            matches.add(match.withScore(score));
        }
        return new Round(round.number(), matches, round.resting());
    }

    private static Round withFirstScore(Round round, Score score) {
        List<Match> matches = new ArrayList<>(round.matches());
        matches.set(0, matches.get(0).withScore(score));
        return new Round(round.number(), matches, round.resting());
    }

    private static Tournament longFutureTournament(int courts, int roundCount, int started) {
        List<Player> players = longNamePlayers();
        List<Round> rounds = new ArrayList<>();
        for (int r = 0; r < roundCount; r++) {
            List<Match> matches = new ArrayList<>();
            List<Integer> playing = new ArrayList<>();
            for (int court = 1; court <= courts; court++) {
                int base = (r * 4 + (court - 1) * 4) % 16;
                matches.add(match(court,
                        players.get(base), players.get(base + 1),
                        players.get(base + 2), players.get(base + 3),
                        null));
                for (int i = base; i < base + 4; i++) {
                    playing.add(i);
                }
            }
            List<Player> resting = new ArrayList<>();
            for (Player player : players) {
                if (!playing.contains(player.id())) {
                    resting.add(player);
                }
            }
            rounds.add(new Round(r + 1, matches, resting));
        }
        return americano(courts, players, rounds, rounds.subList(0, started));
    }

    @Test
    void futureScreenWhenCurrentCompleteHasNextHintAndPickRows() {
        List<Round> plan = plan5();
        Tournament t = americano(1, FIVE, plan, List.of(
                withScore(plan.get(0), new Score(11, 10)),
                withScore(plan.get(1), new Score(11, 10))));

        List<RoundLists.Page> pages = RoundLists.futurePages(TEXTS, t);
        Screen screen = RoundLists.futureScreen(TEXTS, t, pages, 1);

        assertThat(screen.text()).isEqualTo(
                "📅 Будущие раунды"
                        + "\n\nРаунд 3"
                        + "\nИван + Миша — Саша + Олег"
                        + "\nОтдыхают: Пётр"
                        + "\n\nРаунд 4"
                        + "\nПётр + Миша — Саша + Олег"
                        + "\nОтдыхают: Иван"
                        + "\n\nРаунд 5"
                        + "\nИван + Олег — Пётр + Саша"
                        + "\nОтдыхают: Миша"
                        + "\n\nЧтобы сыграть раунд следующим, нажмите его номер.");
        assertThat(covered(screen)).containsExactly(
                "📅 Будущие раунды", "Раунд 3", "Раунд 4", "Раунд 5");
        assertThat(screen.rows()).hasSize(2);
        assertThat(screen.rows().get(0)).extracting(Button::text)
                .containsExactly("▶️ 3", "▶️ 4", "▶️ 5");
        assertThat(screen.rows().get(0)).extracting(Button::data).containsExactly(
                CallbackData.pick(2, 3, RoundLists.control(plan.get(2))),
                CallbackData.pick(2, 4, RoundLists.control(plan.get(3))),
                CallbackData.pick(2, 5, RoundLists.control(plan.get(4))));
        assertThat(screen.rows().get(1)).extracting(Button::text).containsExactly("↩️ К раунду");
        assertThat(screen.forceReply()).isFalse();
    }

    @Test
    void futureScreenWhenCurrentHasNoScoreHasReplaceHint() {
        List<Round> plan = plan5();
        Tournament t = americano(1, FIVE, plan, List.of(plan.get(0)));

        List<RoundLists.Page> pages = RoundLists.futurePages(TEXTS, t);
        Screen screen = RoundLists.futureScreen(TEXTS, t, pages, 1);

        assertThat(roundNumbers(screen.text())).containsExactly(2, 3, 4, 5);
        assertThat(screen.text()).isEqualTo(
                "📅 Будущие раунды"
                        + "\n\nРаунд 2"
                        + "\nИван + Саша — Пётр + Олег"
                        + "\nОтдыхают: Миша"
                        + "\n\nРаунд 3"
                        + "\nИван + Миша — Саша + Олег"
                        + "\nОтдыхают: Пётр"
                        + "\n\nРаунд 4"
                        + "\nПётр + Миша — Саша + Олег"
                        + "\nОтдыхают: Иван"
                        + "\n\nРаунд 5"
                        + "\nИван + Олег — Пётр + Саша"
                        + "\nОтдыхают: Миша"
                        + "\n\nЧтобы сыграть раунд вместо текущего, нажмите его номер.");
        assertThat(screen.rows()).hasSize(2);
        assertThat(screen.rows().get(0)).extracting(Button::text)
                .containsExactly("▶️ 2", "▶️ 3", "▶️ 4", "▶️ 5");
        assertThat(screen.rows().get(0)).extracting(Button::data).containsExactly(
                CallbackData.pick(1, 2, RoundLists.control(plan.get(1))),
                CallbackData.pick(1, 3, RoundLists.control(plan.get(2))),
                CallbackData.pick(1, 4, RoundLists.control(plan.get(3))),
                CallbackData.pick(1, 5, RoundLists.control(plan.get(4))));
    }

    @Test
    void futureScreenWhenPartialScoreHasHintButNoPickButtons() {
        List<Round> plan = plan9();
        Tournament t = americano(2, NINE, plan, List.of(
                withScore(plan.get(0), new Score(11, 10)),
                withFirstScore(plan.get(1), new Score(11, 10))));

        List<RoundLists.Page> pages = RoundLists.futurePages(TEXTS, t);
        Screen screen = RoundLists.futureScreen(TEXTS, t, pages, 1);

        assertThat(screen.text()).isEqualTo(
                "📅 Будущие раунды"
                        + "\n\nРаунд 3"
                        + "\nКорт 1: Иван + Максим — Миша + Олег"
                        + "\nКорт 2: Пётр + Саша — Антон + Коля"
                        + "\nОтдыхают: Дима"
                        + "\n\nВыбрать раунд можно, когда введены все счета текущего.");
        assertThat(covered(screen)).containsExactly("📅 Будущие раунды", "Раунд 3");
        assertThat(screen.rows()).hasSize(1);
        assertThat(buttonTexts(screen)).containsExactly("↩️ К раунду");
        assertThat(buttonData(screen)).containsExactly(CallbackData.back());
    }

    @Test
    void futureScreenWithoutRestingHasListButNoPicksAndNoHint() {
        List<Round> plan = plan8();
        Tournament t = americano(2, eightPlayers(), plan, List.of(withScore(plan.get(0), new Score(11, 10))));

        List<RoundLists.Page> pages = RoundLists.futurePages(TEXTS, t);
        Screen screen = RoundLists.futureScreen(TEXTS, t, pages, 1);

        assertThat(pages).hasSize(1);
        assertThat(screen.text()).isEqualTo(
                "📅 Будущие раунды"
                        + "\n\nРаунд 2"
                        + "\nКорт 1: Иван + Саша — Олег + Максим"
                        + "\nКорт 2: Пётр + Миша — Антон + Дима"
                        + "\n\nРаунд 3"
                        + "\nКорт 1: Иван + Антон — Пётр + Дима"
                        + "\nКорт 2: Саша + Миша — Олег + Максим");
        assertThat(screen.text())
                .doesNotContain("Отдыхают")
                .doesNotContain("нажмите")
                .doesNotContain("Выбрать");
        assertThat(screen.rows()).hasSize(1);
        assertThat(buttonTexts(screen)).containsExactly("↩️ К раунду");
    }

    @Test
    void futureListPaginatesWithoutSplittingRounds() {
        Tournament t = longFutureTournament(3, 20, 1);
        List<RoundLists.Page> pages = RoundLists.futurePages(TEXTS, t);

        assertThat(pages).hasSize(4);
        assertThat(roundNumbers(pages.get(0).text())).isEqualTo(range(2, 7));
        assertThat(roundNumbers(pages.get(1).text())).isEqualTo(range(8, 13));
        assertThat(roundNumbers(pages.get(2).text())).isEqualTo(range(14, 19));
        assertThat(roundNumbers(pages.get(3).text())).isEqualTo(range(20, 20));
        for (int i = 0; i < pages.size(); i++) {
            RoundLists.Page page = pages.get(i);
            assertThat(page.text())
                    .startsWith("📅 Будущие раунды (" + (i + 1) + " из 4)");
            assertThat(page.text().length()).isLessThanOrEqualTo(RoundLists.MAX_PAGE_CHARS);
            assertThat(page.styles().size()).isLessThanOrEqualTo(RoundLists.MAX_PAGE_STYLES);
        }

        Screen first = RoundLists.futureScreen(TEXTS, t, pages, 1);
        assertThat(first.rows()).hasSize(4);
        assertThat(first.rows().get(0)).hasSize(4);
        assertThat(first.rows().get(1)).hasSize(2);
        assertThat(first.rows().get(0)).extracting(Button::text)
                .containsExactly("▶️ 2", "▶️ 3", "▶️ 4", "▶️ 5");
        assertThat(first.rows().get(1)).extracting(Button::text)
                .containsExactly("▶️ 6", "▶️ 7");
        assertThat(first.rows().get(2)).extracting(Button::text).containsExactly("Позже ➡️");
        assertThat(first.rows().get(2).get(0).data()).isEqualTo(CallbackData.future(2));
        assertThat(first.rows().get(3)).extracting(Button::text).containsExactly("↩️ К раунду");

        Screen middle = RoundLists.futureScreen(TEXTS, t, pages, 2);
        assertThat(middle.rows()).hasSize(4);
        assertThat(middle.rows().get(2)).extracting(Button::text)
                .containsExactly("⬅️ Раньше", "Позже ➡️");
        assertThat(middle.rows().get(2)).extracting(Button::data)
                .containsExactly(CallbackData.future(1), CallbackData.future(3));

        Screen last = RoundLists.futureScreen(TEXTS, t, pages, 4);
        assertThat(last.text()).startsWith("📅 Будущие раунды (4 из 4)");
        assertThat(last.rows()).hasSize(3);
        assertThat(last.rows().get(0)).extracting(Button::text).containsExactly("▶️ 20");
        assertThat(last.rows().get(1)).extracting(Button::text).containsExactly("⬅️ Раньше");
        assertThat(last.rows().get(2)).extracting(Button::text).containsExactly("↩️ К раунду");
        assertThat(last.text())
                .endsWith("\n\nЧтобы сыграть раунд вместо текущего, нажмите его номер.");
    }

    @Test
    void screenOfMissingFuturePageOrTournamentWithoutRoundsThrows() {
        List<Round> plan = plan5();
        Tournament t = americano(1, FIVE, plan, List.of(plan.get(0)));
        List<RoundLists.Page> pages = RoundLists.futurePages(TEXTS, t);

        assertThatThrownBy(() -> RoundLists.futureScreen(TEXTS, t, pages, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RoundLists.futureScreen(TEXTS, t, pages, pages.size() + 1))
                .isInstanceOf(IllegalArgumentException.class);

        Tournament noRounds = americano(1, FIVE, plan, List.of());
        assertThatThrownBy(() -> RoundLists.futureScreen(TEXTS, noRounds, RoundLists.futurePages(TEXTS, noRounds), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void controlNumberIsNonNegativeAndDependsOnCompositionNotOnNumber() {
        List<Round> plan = plan5();
        Round first = plan.get(0);
        Round sameComposition = new Round(9, first.matches(), first.resting());
        int control = RoundLists.control(first);

        assertThat(control).isNotNegative();
        assertThat(RoundLists.control(sameComposition)).isEqualTo(control);
        assertThat(RoundLists.control(plan.get(1))).isNotEqualTo(control);
        assertThat(RoundLists.control(new Round(1,
                List.of(match(2, IVAN, PETR, SASHA, MISHA, null)), first.resting())))
                .isNotEqualTo(control);
        assertThat(RoundLists.control(new Round(1, first.matches(), List.of())))
                .isNotEqualTo(control);
        assertThat(RoundLists.control(new Round(1, first.matches(), List.of(PETR))))
                .isNotEqualTo(control);
    }

    @Test
    void hasRestingChecksScheduleRoundsOnly() {
        List<Round> plan = plan5();
        assertThat(RoundLists.hasResting(americano(1, FIVE, plan, List.of(plan.get(0))))).isTrue();
        assertThat(RoundLists.hasResting(
                americano(2, eightPlayers(), plan8(), List.of(plan8().get(0))))).isFalse();
        assertThat(RoundLists.hasResting(tournament(1, fourPlayers(), List.of()))).isFalse();
    }

    @Test
    void futureButtonDataFitsTelegramLimit() {
        List<Round> plan = plan5();
        Tournament t = americano(1, FIVE, plan, List.of(plan.get(0)));
        Screen screen = RoundLists.futureScreen(TEXTS, t, RoundLists.futurePages(TEXTS, t), 1);

        for (String data : buttonData(screen)) {
            assertThat(data.getBytes(java.nio.charset.StandardCharsets.UTF_8).length)
                    .as(data)
                    .isLessThanOrEqualTo(64);
        }
        assertThat(CallbackData.future(999).getBytes(java.nio.charset.StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.pick(16, 16, Integer.MAX_VALUE)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
    }

    @Test
    void historyAndFutureScreensInEnglishAndSpanish() {
        Texts en = Texts.of(Language.EN);
        Texts es = Texts.of(Language.ES);

        Tournament played = tournament(2, eightPlayers(), List.of(
                new Round(1, List.of(
                        match(1, IVAN, PETR, SASHA, MISHA, new Score(11, 10)),
                        match(2, OLEG, ANTON, MAXIM, DIMA, new Score(8, 13))),
                        List.of())));

        Screen historyEn = RoundLists.historyScreen(en, RoundLists.historyPages(en, played), 1);
        assertThat(historyEn.text()).isEqualTo(
                "📜 Played rounds"
                        + "\n\nRound 1"
                        + "\nCourt 1: Иван + Пётр — Саша + Миша, 11:10"
                        + "\nCourt 2: Олег + Антон — Максим + Дима, 8:13"
                        + "\n\nTo correct a score, press the round number.");
        assertThat(buttonTexts(historyEn)).containsExactly("✏️ 1", "↩️ Back to round");
        assertThat(covered(historyEn)).containsExactly(
                "📜 Played rounds", "Round 1", "11:10", "8:13");
        assertThat(historyEn.forceReply()).isFalse();

        Screen historyEs = RoundLists.historyScreen(es, RoundLists.historyPages(es, played), 1);
        assertThat(historyEs.text()).isEqualTo(
                "📜 Rondas jugadas"
                        + "\n\nRonda 1"
                        + "\nPista 1: Иван + Пётр — Саша + Миша, 11:10"
                        + "\nPista 2: Олег + Антон — Максим + Дима, 8:13"
                        + "\n\nPara corregir un resultado, pulsa el número de la ronda.");
        assertThat(buttonTexts(historyEs)).containsExactly("✏️ 1", "↩️ Volver a la ronda");
        assertThat(covered(historyEs)).containsExactly(
                "📜 Rondas jugadas", "Ronda 1", "11:10", "8:13");

        List<Round> plan = plan5();
        Tournament future = americano(1, FIVE, plan, List.of(plan.get(0)));
        String pairs = "\n\nRound 2"
                + "\nИван + Саша — Пётр + Олег"
                + "\nResting: Миша"
                + "\n\nRound 3"
                + "\nИван + Миша — Саша + Олег"
                + "\nResting: Пётр"
                + "\n\nRound 4"
                + "\nПётр + Миша — Саша + Олег"
                + "\nResting: Иван"
                + "\n\nRound 5"
                + "\nИван + Олег — Пётр + Саша"
                + "\nResting: Миша"
                + "\n\nTo play a round instead of the current one, press its number.";
        Screen futureEn = RoundLists.futureScreen(en, future, RoundLists.futurePages(en, future), 1);
        assertThat(futureEn.text()).isEqualTo("📅 Upcoming rounds" + pairs);
        assertThat(covered(futureEn)).containsExactly(
                "📅 Upcoming rounds", "Round 2", "Round 3", "Round 4", "Round 5");
        assertThat(futureEn.rows()).hasSize(2);
        assertThat(futureEn.rows().get(0)).extracting(Button::text)
                .containsExactly("▶️ 2", "▶️ 3", "▶️ 4", "▶️ 5");
        assertThat(futureEn.rows().get(1)).extracting(Button::text)
                .containsExactly("↩️ Back to round");

        String pairsEs = pairs
                .replace("Round ", "Ronda ")
                .replace("Resting: ", "Descansan: ")
                .replace("To play a round instead of the current one, press its number.",
                        "Para jugar una ronda en lugar de la actual, pulsa su número.");
        Screen futureEs = RoundLists.futureScreen(es, future, RoundLists.futurePages(es, future), 1);
        assertThat(futureEs.text()).isEqualTo("📅 Próximas rondas" + pairsEs);
        assertThat(covered(futureEs)).containsExactly(
                "📅 Próximas rondas", "Ronda 2", "Ronda 3", "Ronda 4", "Ronda 5");
        assertThat(futureEs.rows().get(1)).extracting(Button::text)
                .containsExactly("↩️ Volver a la ronda");
    }
}
