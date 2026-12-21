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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScreensTest {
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
    private static final Player LENA = new Player(9, "Лена");
    private static final Player ROMA = new Player(10, "Рома");
    private static final Player YURA = new Player(11, "Юра");

    private static final List<String> FOUR_NAMES = List.of("Иван", "Пётр", "Саша", "Миша");

    private static Match court1(Score score) {
        return new Match(1, new Pair(IVAN, PETR), new Pair(SASHA, MISHA), score);
    }

    private static Match court2(Score score) {
        return new Match(2, new Pair(OLEG, ANTON), new Pair(MAXIM, DIMA), score);
    }

    private static Match court3(Score score) {
        return new Match(3, new Pair(KOLYA, LENA), new Pair(ROMA, YURA), score);
    }

    private static List<Player> twelvePlayers() {
        return List.of(IVAN, PETR, SASHA, MISHA, OLEG, ANTON, MAXIM, DIMA, KOLYA, LENA, ROMA, YURA);
    }

    private static Round round(int number, List<Match> matches, List<Player> resting) {
        return new Round(number, matches, resting);
    }

    private static Tournament tournament(Mode mode, Scoring scoring, List<Player> players,
            List<Round> schedule, List<Round> rounds) {
        return new Tournament(mode, scoring, Math.min(4, players.size() / 4), players, schedule, rounds, false);
    }

    private static Tournament americano(Scoring scoring, List<Round> schedule, List<Round> rounds) {
        return tournament(Mode.AMERICANO, scoring, List.of(IVAN, PETR, SASHA, MISHA), schedule, rounds);
    }

    private static Tournament americano8(Scoring scoring, List<Round> schedule, List<Round> rounds) {
        return tournament(Mode.AMERICANO, scoring,
                List.of(IVAN, PETR, SASHA, MISHA, OLEG, ANTON, MAXIM, DIMA), schedule, rounds);
    }

    private static List<Round> schedule3() {
        return List.of(
                round(1, List.of(court1(null)), List.of()),
                round(2, List.of(court1(null)), List.of()),
                round(3, List.of(court1(null)), List.of()));
    }

    private static List<Button> buttons(Screen screen) {
        List<Button> flat = new ArrayList<>();
        screen.rows().forEach(flat::addAll);
        return flat;
    }

    private static List<String> texts(Screen screen) {
        return buttons(screen).stream().map(Button::text).toList();
    }

    private static List<String> dataOf(Screen screen) {
        return buttons(screen).stream().map(Button::data).toList();
    }

    @Test
    void chooseLanguageScreenHasOneButtonPerRow() {
        Screen screen = Screens.chooseLanguage(TEXTS);

        assertThat(screen.text()).isEqualTo("Выберите язык / Choose language / Elige idioma");
        assertThat(screen.rows()).extracting(List::size).containsExactly(1, 1, 1);
        assertThat(texts(screen)).containsExactly("🇷🇺 Русский", "🇬🇧 English", "🇪🇸 Español");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.LANGUAGE_RU,
                CallbackData.LANGUAGE_EN,
                CallbackData.LANGUAGE_ES);
        assertThat(screen.forceReply()).isFalse();
    }

    @Test
    void chooseModeScreen() {
        Screen screen = Screens.chooseMode(TEXTS);

        assertThat(screen.text()).isEqualTo("Выберите режим турнира.");
        assertThat(texts(screen)).containsExactly("Американо", "Мексикано", "🌐 Язык");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.mode(Mode.AMERICANO),
                CallbackData.mode(Mode.MEXICANO),
                CallbackData.LANGUAGE);
        assertThat(screen.rows()).extracting(List::size).containsExactly(2, 1);
        assertThat(screen.forceReply()).isFalse();
    }

    @Test
    void chooseScoringScreen() {
        Screen screen = Screens.chooseScoring(TEXTS);

        assertThat(screen.text()).isEqualTo("Выберите вариант счёта.");
        assertThat(texts(screen)).containsExactly("До N очков", "В сумме N очков");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.scoring(ScoringType.RACE_TO),
                CallbackData.scoring(ScoringType.TOTAL));
        assertThat(screen.forceReply()).isFalse();
    }

    @Test
    void choosePointsForRaceToScreen() {
        Screen screen = Screens.choosePoints(TEXTS, ScoringType.RACE_TO);

        assertThat(screen.text()).isEqualTo("Выберите N для варианта «до N очков».");
        assertThat(texts(screen)).containsExactly("16", "21", "24", "Другое");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.points(16),
                CallbackData.points(21),
                CallbackData.points(24),
                CallbackData.pointsOther());
    }

    @Test
    void choosePointsForTotalScreen() {
        Screen screen = Screens.choosePoints(TEXTS, ScoringType.TOTAL);

        assertThat(screen.text()).isEqualTo(
                "Выберите N для варианта «в сумме N очков». N должно быть нечётным.");
        assertThat(texts(screen)).containsExactly("15", "21", "25", "31", "Другое");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.points(15),
                CallbackData.points(21),
                CallbackData.points(25),
                CallbackData.points(31),
                CallbackData.pointsOther());
    }

    @Test
    void enterPointsScreenAsksForReplyWithoutButtons() {
        Screen screen = Screens.enterPoints(TEXTS);

        assertThat(screen.text()).isEqualTo(
                "Введите N — целое число от 5 до 63. "
                        + "Для варианта «в сумме N очков» N должно быть нечётным.");
        assertThat(screen.rows()).isEmpty();
        assertThat(screen.forceReply()).isTrue();
    }

    @Test
    void chooseCourtsScreen() {
        Screen screen = Screens.chooseCourts(TEXTS);

        assertThat(screen.text()).isEqualTo("Сколько кортов будет занято?");
        assertThat(texts(screen)).containsExactly("1", "2", "3", "4");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.courts(1),
                CallbackData.courts(2),
                CallbackData.courts(3),
                CallbackData.courts(4));
    }

    @Test
    void enterPlayersScreenWithoutNamesAsksForReplyWithExample() {
        Screen screen = Screens.enterPlayers(TEXTS, List.of());

        assertThat(screen.text()).isEqualTo(
                "👥 Кто играет?\n"
                        + "\nОтправьте имена игроков, от 4 до 16. Каждое имя с новой строки:\n"
                        + "\nИван\nПётр К.\nАнна\n"
                        + "\nМожно и по одному, отдельными сообщениями.");
        assertThat(screen.rows()).isEmpty();
        assertThat(screen.forceReply()).isTrue();
        assertThat(screen.styles()).hasSize(2);
        assertThat(screen.styles().get(0).kind()).isEqualTo(TextStyle.Kind.BOLD);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("👥 Кто играет?");
        assertThat(screen.styles().get(1).kind()).isEqualTo(TextStyle.Kind.PRE);
        assertThat(covered(screen, screen.styles().get(1))).isEqualTo("Иван\nПётр К.\nАнна");
    }

    @Test
    void enterPlayersScreenShowsListAndRemoveButton() {
        Screen screen = Screens.enterPlayers(TEXTS, List.of("Иван", "Пётр"));

        assertThat(screen.text()).isEqualTo(
                "👥 Игроки: 2 (нужно от 4 до 16)\n"
                        + "\n1. Иван\n2. Пётр\n"
                        + "\nОтправьте ещё имена, каждое с новой строки.");
        assertThat(texts(screen)).containsExactly("❌ Удалить игрока");
        assertThat(dataOf(screen)).containsExactly(CallbackData.remove());
        assertThat(screen.forceReply()).isFalse();
        assertThat(screen.styles()).hasSize(1);
        assertThat(screen.styles().get(0).kind()).isEqualTo(TextStyle.Kind.BOLD);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("👥 Игроки: 2");
    }

    @Test
    void enterPlayersScreenWithFourNamesOffersStart() {
        Screen screen = Screens.enterPlayers(TEXTS, FOUR_NAMES);

        assertThat(screen.text()).isEqualTo(
                "👥 Игроки: 4\n"
                        + "\n1. Иван\n2. Пётр\n3. Саша\n4. Миша\n"
                        + "\nОтправьте ещё имена или нажмите «▶️ Начать».");
        assertThat(screen.styles()).hasSize(1);
        assertThat(screen.styles().get(0).kind()).isEqualTo(TextStyle.Kind.BOLD);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("👥 Игроки: 4");
    }

    @Test
    void enterPlayersScreenWithFifteenNamesStillAsksForMore() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            names.add("Игрок " + (i + 1));
        }
        Screen screen = Screens.enterPlayers(TEXTS, names);

        assertThat(screen.text())
                .startsWith("👥 Игроки: 15\n")
                .endsWith("\n\nОтправьте ещё имена или нажмите «▶️ Начать».");
        assertThat(texts(screen)).containsExactly("❌ Удалить игрока", "▶️ Начать");
    }

    @Test
    void enterPlayersScreenWithSixteenNamesSaysMaximumReached() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            names.add("Игрок " + (i + 1));
        }
        Screen screen = Screens.enterPlayers(TEXTS, names);

        assertThat(screen.text())
                .startsWith("👥 Игроки: 16\n")
                .endsWith("\n\nНабрано максимум игроков. Нажмите «▶️ Начать».");
        assertThat(screen.styles()).hasSize(1);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("👥 Игроки: 16");
    }

    @Test
    void startButtonAppearsOnlyWithFourPlayers() {
        Screen three = Screens.enterPlayers(TEXTS, List.of("Иван", "Пётр", "Саша"));
        Screen four = Screens.enterPlayers(TEXTS, FOUR_NAMES);

        assertThat(texts(three)).containsExactly("❌ Удалить игрока");
        assertThat(texts(four)).containsExactly("❌ Удалить игрока", "▶️ Начать");
        assertThat(dataOf(four)).containsExactly(CallbackData.remove(), CallbackData.start());
    }

    @Test
    void removePlayerScreenListsEveryPlayer() {
        Screen screen = Screens.removePlayer(TEXTS, FOUR_NAMES);

        assertThat(screen.text()).isEqualTo(
                "Выберите игрока для удаления.\n\nИгроки:\n1. Иван\n2. Пётр\n3. Саша\n4. Миша");
        assertThat(texts(screen)).containsExactly(
                "❌ Иван", "❌ Пётр", "❌ Саша", "❌ Миша", "↩️ Назад");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.removePlayer(0, 4),
                CallbackData.removePlayer(1, 4),
                CallbackData.removePlayer(2, 4),
                CallbackData.removePlayer(3, 4),
                CallbackData.back());
    }

    @Test
    void removePlayerScreenPutsAtMostTwoNamesInRow() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            names.add("Игрок " + (i + 1));
        }
        Screen screen = Screens.removePlayer(TEXTS, names);

        for (List<Button> row : screen.rows()) {
            assertThat(row).hasSizeLessThanOrEqualTo(2);
        }
        assertThat(texts(screen)).endsWith("↩️ Назад");
        assertThat(dataOf(screen)).endsWith(CallbackData.back());
    }

    @Test
    void confirmFinishScreenWhenLastRoundComplete() {
        Tournament americano = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(3, List.of(court1(new Score(21, 15))), List.of())));
        Tournament mexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));

        for (Tournament t : List.of(americano, mexicano)) {
            Screen screen = Screens.confirmFinish(TEXTS, t);

            assertThat(screen.text()).isEqualTo("Завершить турнир?");
            assertThat(texts(screen)).containsExactly("✅ Да", "❌ Нет");
            assertThat(dataOf(screen)).containsExactly(CallbackData.finishYes(), CallbackData.finishNo());
        }
    }

    @Test
    void confirmFinishScreenWhenLastRoundHasNoScore() {
        Tournament americano = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 5))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of()),
                        round(3, List.of(court1(null)), List.of())));
        Tournament mexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                twelvePlayers(), List.of(),
                List.of(round(3, List.of(court1(null), court2(null), court3(null)), List.of())));

        assertThat(Screens.confirmFinish(TEXTS, americano).text())
                .isEqualTo("Завершить турнир? Раунд 3 без счёта не будет учтён.");
        assertThat(Screens.confirmFinish(TEXTS, mexicano).text())
                .isEqualTo("Завершить турнир? Раунд 3 без счёта не будет учтён.");
    }

    @Test
    void confirmFinishScreenWhenMexicanoRoundIsPartlyEntered() {
        Tournament t = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                twelvePlayers(), List.of(),
                List.of(
                        round(1, List.of(court1(new Score(21, 5))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of()),
                        round(3, List.of(court1(null), court2(new Score(11, 10)), court3(null)), List.of())));

        Screen screen = Screens.confirmFinish(TEXTS, t);

        assertThat(screen.text()).isEqualTo(
                "Завершить турнир? Введённые счета раунда 3 будут учтены."
                        + "\n\nБез счёта, не учитываются: корт 1, корт 3");
        assertThat(texts(screen)).containsExactly("✅ Да", "❌ Нет");
        assertThat(dataOf(screen)).containsExactly(CallbackData.finishYes(), CallbackData.finishNo());
    }

    @Test
    void confirmFinishScreenWhenAmericanoRoundIsPartlyEntered() {
        Tournament t = tournament(Mode.AMERICANO, new Scoring(ScoringType.TOTAL, 21),
                twelvePlayers(), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 5))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of()),
                        round(3, List.of(
                                court1(new Score(11, 10)),
                                court2(new Score(14, 7)),
                                court3(null)), List.of())));

        assertThat(Screens.confirmFinish(TEXTS, t).text()).isEqualTo(
                "Завершить турнир? Раунд 3 введён не полностью и не будет учтён."
                        + "\n\nПропадут счета:"
                        + "\nКорт 1: Иван + Пётр — Саша + Миша, 11:10"
                        + "\nКорт 2: Олег + Антон — Максим + Дима, 14:7");
    }

    @Test
    void confirmRestartScreen() {
        Screen screen = Screens.confirmRestart(TEXTS);

        assertThat(screen.text()).isEqualTo("Уже идёт турнир. Завершить его и начать новый?");
        assertThat(texts(screen)).containsExactly("✅ Да", "❌ Нет");
        assertThat(dataOf(screen)).containsExactly(CallbackData.restartYes(), CallbackData.restartNo());
    }

    @Test
    void roundScreenShowsCourtsPairsScoreAndResting() {
        Tournament t = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA, KOLYA),
                List.of(),
                List.of(round(2, List.of(court1(new Score(21, 15))), List.of(KOLYA))));
        Screen screen = Screens.round(TEXTS, t);

        assertThat(screen.text()).isEqualTo(
                "Раунд 2"
                        + "\n\nКорт 1\nИван + Пётр — Саша + Миша\nСчёт: 21:15"
                        + "\n\nОтдыхают: Коля");
        assertThat(texts(screen)).containsExactly(
                "✏️ Корт 1", "📊 Таблица", "🏁 Завершить турнир",
                "📜 Сыгранные", "➡️ Следующий раунд");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.edit(2, 1),
                CallbackData.table(),
                CallbackData.finish(),
                CallbackData.history(1),
                CallbackData.next(2));
    }

    @Test
    void roundScreenShowsEveryCourtAndUnsetScore() {
        Tournament t = americano8(new Scoring(ScoringType.RACE_TO, 16),
                schedule3(),
                List.of(round(1, List.of(court1(new Score(16, 10)), court2(null)), List.of())));
        Screen screen = Screens.round(TEXTS, t);

        assertThat(screen.text()).isEqualTo(
                "Раунд 1 из 3"
                        + "\n\nКорт 1\nИван + Пётр — Саша + Миша\nСчёт: 16:10"
                        + "\n\nКорт 2\nОлег + Антон — Максим + Дима\nСчёт: не введён");
        assertThat(texts(screen)).containsExactly(
                "✏️ Корт 1", "✏️ Корт 2", "📊 Таблица", "🏁 Завершить турнир", "📅 Будущие");
        assertThat(dataOf(screen)).contains(CallbackData.future(1));
    }

    @Test
    void nextRoundButtonOnlyWhenAllScoresEntered() {
        Tournament incomplete = americano8(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 5)), court2(null)), List.of())));
        Tournament complete = americano8(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 5)), court2(new Score(11, 21))), List.of())));

        assertThat(texts(Screens.round(TEXTS, incomplete)))
                .contains("🏁 Завершить турнир")
                .doesNotContain("➡️ Следующий раунд")
                .doesNotContain("🏆 Итоги");
        assertThat(texts(Screens.round(TEXTS, complete)))
                .contains("➡️ Следующий раунд")
                .doesNotContain("🏆 Итоги");
    }

    @Test
    void resultsButtonReplacesNextAfterLastAmericanoRound() {
        Tournament lastRound = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 5))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of()),
                        round(3, List.of(court1(new Score(21, 9))), List.of())));
        Screen screen = Screens.round(TEXTS, lastRound);

        assertThat(texts(screen)).containsExactly(
                "✏️ Корт 1", "📊 Таблица", "📜 Сыгранные", "🏆 Итоги");
        assertThat(dataOf(screen)).containsExactly(
                CallbackData.edit(3, 1),
                CallbackData.table(),
                CallbackData.history(1),
                CallbackData.results(3));
    }

    @Test
    void finishButtonStaysWhileLastAmericanoRoundIsIncomplete() {
        Tournament incompleteLast = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 5))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of()),
                        round(3, List.of(court1(null)), List.of())));
        Tournament earlierRound = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 5))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of())));

        assertThat(texts(Screens.round(TEXTS, incompleteLast))).contains("🏁 Завершить турнир");
        assertThat(texts(Screens.round(TEXTS, earlierRound)))
                .contains("🏁 Завершить турнир", "➡️ Следующий раунд")
                .doesNotContain("🏆 Итоги");
    }

    @Test
    void mexicanoKeepsNextRoundAfterCompleteRound() {
        Tournament t = tournament(Mode.MEXICANO, new Scoring(ScoringType.RACE_TO, 16),
                List.of(IVAN, PETR, SASHA, MISHA),
                List.of(),
                List.of(round(7, List.of(court1(new Score(16, 3))), List.of())));
        Screen screen = Screens.round(TEXTS, t);

        assertThat(texts(screen))
                .contains("➡️ Следующий раунд")
                .doesNotContain("🏆 Итоги");
        assertThat(dataOf(screen)).contains(CallbackData.next(7));
    }

    @Test
    void historyButtonAppearsOnlyWithFinishedRoundInBothModes() {
        Tournament mexicanoUnfinished = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament mexicanoFinished = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));
        Tournament americanoUnfinished = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament americanoWithFinishedRound = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of()),
                        round(2, List.of(court1(null)), List.of())));
        Tournament americanoFinished = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));

        assertThat(texts(Screens.round(TEXTS, mexicanoUnfinished))).doesNotContain("📜 Сыгранные");
        assertThat(texts(Screens.round(TEXTS, americanoUnfinished))).doesNotContain("📜 Сыгранные");
        assertThat(texts(Screens.round(TEXTS, mexicanoFinished))).contains("📜 Сыгранные");
        assertThat(texts(Screens.round(TEXTS, americanoWithFinishedRound))).contains("📜 Сыгранные");
        assertThat(texts(Screens.round(TEXTS, americanoFinished))).contains("📜 Сыгранные");
    }

    @Test
    void historyButtonIsOwnRowRightAfterTableRow() {
        Tournament mexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));
        Tournament americano = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));

        Screen mexicanoScreen = Screens.round(TEXTS, mexicano);
        assertThat(mexicanoScreen.rows().get(1)).extracting(Button::text)
                .contains("📊 Таблица");
        assertThat(mexicanoScreen.rows().get(2)).extracting(Button::text)
                .containsExactly("📜 Сыгранные");
        assertThat(mexicanoScreen.rows().get(2).get(0).data()).isEqualTo(CallbackData.history(1));

        Screen americanoScreen = Screens.round(TEXTS, americano);
        assertThat(americanoScreen.rows().get(1)).extracting(Button::text)
                .contains("📊 Таблица");
        assertThat(americanoScreen.rows().get(2)).extracting(Button::text)
                .containsExactly("📜 Сыгранные", "📅 Будущие");
        assertThat(americanoScreen.rows().get(2).get(0).data()).isEqualTo(CallbackData.history(1));
        assertThat(americanoScreen.rows().get(2).get(1).data()).isEqualTo(CallbackData.future(1));
    }

    @Test
    void historyButtonOpensLastPage() {
        List<Round> many = new ArrayList<>();
        for (int number = 1; number <= 9; number++) {
            many.add(round(number, List.of(court1(new Score(21, 15))), List.of()));
        }
        Tournament t = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(), many);

        Screen screen = Screens.round(TEXTS, t);

        assertThat(texts(screen)).contains("📜 Сыгранные");
        assertThat(dataOf(screen)).contains(CallbackData.history(2));
    }

    private static List<Round> schedule5() {
        List<Round> rounds = new ArrayList<>();
        for (int number = 1; number <= 3; number++) {
            rounds.add(new Round(number, List.of(court1(null)), List.of(OLEG)));
        }
        return rounds;
    }

    private static Tournament americano5(Scoring scoring, List<Round> schedule, List<Round> rounds) {
        return new Tournament(Mode.AMERICANO, scoring, 1,
                List.of(IVAN, PETR, SASHA, MISHA, OLEG), schedule, rounds, false);
    }

    @Test
    void futureButtonOnlyInAmericanoWithUnstartedRounds() {
        Tournament mexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));
        Tournament americanoAllStarted = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 15))), List.of()),
                        round(2, List.of(court1(new Score(21, 15))), List.of()),
                        round(3, List.of(court1(new Score(21, 15))), List.of())));
        Tournament americanoUnstarted = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));

        assertThat(texts(Screens.round(TEXTS, mexicano))).doesNotContain("📅 Будущие");
        assertThat(texts(Screens.round(TEXTS, americanoAllStarted))).doesNotContain("📅 Будущие");
        assertThat(texts(Screens.round(TEXTS, americanoUnstarted))).contains("📅 Будущие");
        assertThat(dataOf(Screens.round(TEXTS, americanoUnstarted))).contains(CallbackData.future(1));
    }

    @Test
    void futureButtonIsAloneInRowWithoutHistory() {
        Tournament t = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Screen screen = Screens.round(TEXTS, t);

        assertThat(screen.rows().get(1)).extracting(Button::text)
                .contains("📊 Таблица");
        assertThat(screen.rows().get(2)).extracting(Button::text)
                .containsExactly("📅 Будущие");
        assertThat(screen.rows().get(2).get(0).data()).isEqualTo(CallbackData.future(1));
    }

    @Test
    void totalScoreScreenOffersEveryScoreOfFirstPair() {
        Tournament t = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Screen screen = Screens.scoreTotal(TEXTS, t, 1, 1);

        assertThat(screen.text()).isEqualTo(
                "Корт 1\nИван + Пётр — Саша + Миша"
                        + "\n\nВведите очки пары Иван + Пётр");
        assertThat(texts(screen)).containsExactly(
                "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12",
                "13", "14", "15", "16", "17", "18", "19", "20", "21", "↩️ К раунду");
        List<String> expectedData = new ArrayList<>();
        for (int value = 0; value <= 21; value++) {
            expectedData.add(CallbackData.score(1, 1, value, 21 - value));
        }
        expectedData.add(CallbackData.back());
        assertThat(dataOf(screen)).containsExactlyElementsOf(expectedData);
    }

    @Test
    void raceToScoreFirstScreenOffersEveryPointsOfFirstPair() {
        Tournament t = americano(new Scoring(ScoringType.RACE_TO, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Screen screen = Screens.scoreFirst(TEXTS, t, 1, 1);

        assertThat(screen.text()).isEqualTo(
                "Корт 1\nИван + Пётр — Саша + Миша"
                        + "\n\nВведите очки пары Иван + Пётр");
        List<String> expectedData = new ArrayList<>();
        for (int value = 0; value < 21; value++) {
            expectedData.add(CallbackData.score(1, 1, value, 21));
        }
        expectedData.add(CallbackData.firstWon(1, 1));
        expectedData.add(CallbackData.back());
        assertThat(dataOf(screen)).containsExactlyElementsOf(expectedData);
        assertThat(texts(screen).get(21)).isEqualTo("21");
    }

    @Test
    void raceToScoreSecondScreenOffersEveryPointsOfSecondPair() {
        Tournament t = americano(new Scoring(ScoringType.RACE_TO, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Screen screen = Screens.scoreSecond(TEXTS, t, 1, 1);

        assertThat(screen.text()).isEqualTo(
                "Корт 1\nИван + Пётр — Саша + Миша"
                        + "\n\nУ пары Иван + Пётр — 21."
                        + "\nВведите очки пары Саша + Миша");
        assertThat(texts(screen)).containsExactly(
                "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12",
                "13", "14", "15", "16", "17", "18", "19", "20", "↩️ К раунду");
        List<String> expectedData = new ArrayList<>();
        for (int value = 0; value < 21; value++) {
            expectedData.add(CallbackData.score(1, 1, 21, value));
        }
        expectedData.add(CallbackData.back());
        assertThat(dataOf(screen)).containsExactlyElementsOf(expectedData);
    }

    @Test
    void scoreAndRemoveScreensEndWithSeparateBackRow() {
        Tournament t = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament raceTo = americano(new Scoring(ScoringType.RACE_TO, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));

        assertBackRow(Screens.scoreTotal(TEXTS, t, 1, 1), "↩️ К раунду");
        assertBackRow(Screens.scoreFirst(TEXTS, raceTo, 1, 1), "↩️ К раунду");
        assertBackRow(Screens.scoreSecond(TEXTS, raceTo, 1, 1), "↩️ К раунду");
        assertBackRow(Screens.removePlayer(TEXTS, FOUR_NAMES), "↩️ Назад");
    }

    private static void assertBackRow(Screen screen, String text) {
        List<Button> lastRow = screen.rows().get(screen.rows().size() - 1);

        assertThat(lastRow).containsExactly(new Button(text, CallbackData.back()));
    }

    @Test
    void scoreRowsHaveAtMostEightButtons() {
        Tournament t = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament raceTo = americano(new Scoring(ScoringType.RACE_TO, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));

        for (Screen screen : List.of(
                Screens.scoreTotal(TEXTS, t, 1, 1),
                Screens.scoreFirst(TEXTS, raceTo, 1, 1),
                Screens.scoreSecond(TEXTS, raceTo, 1, 1))) {
            for (List<Button> row : screen.rows()) {
                assertThat(row).hasSizeLessThanOrEqualTo(8);
            }
        }
    }

    @Test
    void maximumScoreScreenStaysWithinHundredButtons() {
        Tournament total = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 63),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament raceTo = tournament(Mode.MEXICANO, new Scoring(ScoringType.RACE_TO, 63),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(null)), List.of())));

        assertThat(buttons(Screens.scoreTotal(TEXTS, total, 1, 1))).hasSizeLessThanOrEqualTo(100);
        assertThat(buttons(Screens.scoreFirst(TEXTS, raceTo, 1, 1))).hasSizeLessThanOrEqualTo(100);
        assertThat(buttons(Screens.scoreSecond(TEXTS, raceTo, 1, 1))).hasSizeLessThanOrEqualTo(100);
    }

    @Test
    void correctRoundScreenShowsMatchesCourtChoiceAndBackToList() {
        Tournament t = americano8(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15)), court2(new Score(11, 10))),
                        List.of())));

        Screen screen = Screens.correctRound(TEXTS, t, 1);

        assertThat(screen.text()).isEqualTo(
                "Раунд 1"
                        + "\nКорт 1: Иван + Пётр — Саша + Миша, 21:15"
                        + "\nКорт 2: Олег + Антон — Максим + Дима, 11:10"
                        + "\n\nВыберите корт.");
        assertThat(screen.rows()).hasSize(2);
        assertThat(screen.rows().get(0)).extracting(Button::text)
                .containsExactly("✏️ Корт 1", "✏️ Корт 2");
        assertThat(screen.rows().get(0)).extracting(Button::data)
                .containsExactly(CallbackData.correctCourt(1, 1), CallbackData.correctCourt(1, 2));
        assertThat(screen.rows().get(1)).extracting(Button::text).containsExactly("↩️ К списку");
        assertThat(screen.rows().get(1).get(0).data()).isEqualTo(CallbackData.history(1));
        assertThat(screen.styles()).hasSize(3);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("Раунд 1");
        assertThat(covered(screen, screen.styles().get(1))).isEqualTo("21:15");
        assertThat(covered(screen, screen.styles().get(2))).isEqualTo("11:10");
        assertThat(screen.forceReply()).isFalse();
    }

    @Test
    void correctRoundShowsPairsFixedLineOnlyForEarlierMexicanoRounds() {
        List<Match> matches = List.of(court1(new Score(21, 15)), court2(new Score(14, 7)));
        List<Match> later = List.of(court1(new Score(21, 9)), court2(new Score(11, 10)));
        Tournament mexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA, OLEG, ANTON, MAXIM, DIMA), List.of(),
                List.of(round(1, matches, List.of()), round(2, later, List.of())));
        Tournament americano = americano8(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(
                        round(1, List.of(court1(new Score(21, 15))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of())));

        assertThat(Screens.correctRound(TEXTS, mexicano, 1).text())
                .contains("\n\nПары следующих раундов уже составлены и не изменятся."
                        + "\n\nВыберите корт.");
        assertThat(Screens.correctRound(TEXTS, mexicano, 2).text())
                .doesNotContain("Пары следующих")
                .endsWith("\n\nВыберите корт.");
        assertThat(Screens.correctRound(TEXTS, americano, 1).text())
                .doesNotContain("Пары следующих");
    }

    @Test
    void correctionScoreScreenWithOneCourtGoesBackToList() {
        Tournament t = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));

        Screen screen = Screens.correctTotal(TEXTS, t, 1, 1);

        List<Button> lastRow = screen.rows().get(screen.rows().size() - 1);
        assertThat(lastRow).containsExactly(new Button("↩️ Назад", CallbackData.history(1)));
    }

    @Test
    void correctionTotalScreenReusesButtonsWithCorrectData() {
        Tournament t = americano8(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15)), court2(new Score(11, 10))),
                        List.of())));

        Screen screen = Screens.correctTotal(TEXTS, t, 1, 1);

        assertThat(screen.text()).isEqualTo(
                "Корт 1\nИван + Пётр — Саша + Миша"
                        + "\n\nВведите очки пары Иван + Пётр");
        List<String> expectedData = new ArrayList<>();
        for (int value = 0; value <= 21; value++) {
            expectedData.add(CallbackData.correctScore(1, 1, value, 21 - value));
        }
        expectedData.add(CallbackData.correct(1));
        assertThat(dataOf(screen)).containsExactlyElementsOf(expectedData);
        assertThat(texts(screen).get(22)).isEqualTo("↩️ Назад");
    }

    @Test
    void correctionRaceToScreensReuseButtonsWithCorrectData() {
        Tournament t = americano8(new Scoring(ScoringType.RACE_TO, 16), schedule3(),
                List.of(round(1, List.of(court1(new Score(16, 5)), court2(new Score(16, 7))),
                        List.of())));

        Screen first = Screens.correctFirst(TEXTS, t, 1, 1);
        List<String> expectedFirst = new ArrayList<>();
        for (int value = 0; value < 16; value++) {
            expectedFirst.add(CallbackData.correctScore(1, 1, value, 16));
        }
        expectedFirst.add(CallbackData.correctFirstWon(1, 1));
        expectedFirst.add(CallbackData.correct(1));
        assertThat(dataOf(first)).containsExactlyElementsOf(expectedFirst);
        assertThat(texts(first).get(16)).isEqualTo("16");
        assertThat(texts(first).get(17)).isEqualTo("↩️ Назад");

        Screen second = Screens.correctSecond(TEXTS, t, 1, 1);
        List<String> expectedSecond = new ArrayList<>();
        for (int value = 0; value < 16; value++) {
            expectedSecond.add(CallbackData.correctScore(1, 1, 16, value));
        }
        expectedSecond.add(CallbackData.correct(1));
        assertThat(dataOf(second)).containsExactlyElementsOf(expectedSecond);
        assertThat(second.text()).isEqualTo(
                "Корт 1\nИван + Пётр — Саша + Миша"
                        + "\n\nУ пары Иван + Пётр — 16."
                        + "\nВведите очки пары Саша + Миша");
        assertThat(texts(second).get(16)).isEqualTo("↩️ Назад");
    }

    @Test
    void correctionScoreScreenShowsPairsFixedForEarlierMexicanoRound() {
        Tournament t = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(
                        round(1, List.of(court1(new Score(21, 15))), List.of()),
                        round(2, List.of(court1(new Score(21, 7))), List.of())));

        assertThat(Screens.correctTotal(TEXTS, t, 1, 1).text()).isEqualTo(
                "Корт 1\nИван + Пётр — Саша + Миша"
                        + "\n\nПары следующих раундов уже составлены и не изменятся."
                        + "\n\nВведите очки пары Иван + Пётр");
        assertThat(Screens.correctTotal(TEXTS, t, 2, 1).text())
                .doesNotContain("Пары следующих")
                .endsWith("\n\nВведите очки пары Иван + Пётр");
    }

    private static final String TABLE_NOTE = "В скобках — разница мячей";

    private static Tournament finishedOneMatch() {
        return americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));
    }

    private static final String ONE_MATCH_TABLE = "🥇 Иван · 21 (+6)"
            + "\n🥈 Пётр · 21 (+6)"
            + "\n🥉 Саша · 15 (−6)"
            + "\n4. Миша · 15 (−6)";

    @Test
    void tableScreenShowsRowsWithMedalsAndDiff() {
        Screen screen = Screens.table(TEXTS, finishedOneMatch());

        assertThat(screen.text()).isEqualTo(
                "📊 Таблица\n\n" + ONE_MATCH_TABLE + "\n\n" + TABLE_NOTE);
        assertThat(texts(screen)).containsExactly("↩️ К раунду");
        assertThat(dataOf(screen)).containsExactly(CallbackData.back());
    }

    @Test
    void resultsScreenShowsSameRowsUnderFinishTitle() {
        Screen screen = Screens.results(TEXTS, finishedOneMatch());

        assertThat(screen.text()).isEqualTo(
                "🏆 Турнир завершён\n\n" + ONE_MATCH_TABLE + "\n\n" + TABLE_NOTE);
        assertThat(texts(screen)).containsExactly("🎾 Новый турнир");
        assertThat(dataOf(screen)).containsExactly(CallbackData.newTournament());
    }

    @Test
    void tableScreenStylesBoldTitleNamesAndPointsOnly() {
        Screen screen = Screens.table(TEXTS, finishedOneMatch());

        assertBoldFragments(screen, "📊 Таблица",
                "Иван", "21", "Пётр", "21", "Саша", "15", "Миша", "15");
    }

    @Test
    void resultsScreenStylesBoldTitleNamesAndPointsOnly() {
        Screen screen = Screens.results(TEXTS, finishedOneMatch());

        assertBoldFragments(screen, "🏆 Турнир завершён",
                "Иван", "21", "Пётр", "21", "Саша", "15", "Миша", "15");
        assertThat(covered(screen, screen.styles().get(1)))
                .isEqualTo("Иван")
                .doesNotContain("🥇");
    }

    @Test
    void resultsCaptionScreenNamesWinnerBoldWithNewTournamentButton() {
        Screen screen = Screens.resultsCaption(TEXTS, finishedOneMatch());

        assertThat(screen.text()).isEqualTo("🏆 Турнир завершён! Победитель — Иван");
        assertThat(texts(screen)).containsExactly("🎾 Новый турнир");
        assertThat(dataOf(screen)).containsExactly(CallbackData.newTournament());
        assertThat(screen.forceReply()).isFalse();
        assertThat(screen.styles()).hasSize(1);
        assertThat(screen.styles().get(0).kind()).isEqualTo(TextStyle.Kind.BOLD);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("Иван");
    }

    @Test
    void finishedScreenIsShortTextWithoutButtons() {
        Screen screen = Screens.finished(TEXTS);

        assertThat(screen.text()).isEqualTo("🏁 Турнир завершён");
        assertThat(screen.rows()).isEmpty();
        assertThat(screen.styles()).isEmpty();
        assertThat(screen.forceReply()).isFalse();
    }

    private static void assertBoldFragments(Screen screen, String title, String... fragments) {
        List<String> expected = new ArrayList<>();
        expected.add(title);
        expected.addAll(List.of(fragments));

        assertThat(screen.styles()).hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            TextStyle style = screen.styles().get(i);
            assertThat(style.kind()).as("style #%d", i).isEqualTo(TextStyle.Kind.BOLD);
            assertThat(covered(screen, style)).as("fragment #%d", i).isEqualTo(expected.get(i));
        }
        assertThat(screen.text().substring(0, title.length())).isEqualTo(title);
        assertThat(screen.text().substring(title.length(), title.length() + 1)).isEqualTo("\n");
    }

    private static String covered(Screen screen, TextStyle style) {
        return screen.text().substring(style.offset(), style.offset() + style.length());
    }

    @Test
    void withoutFinishedRoundsPlacesArePlainNumbers() {
        Tournament t = tournament(Mode.AMERICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(new Player(0, "Константин Петров"), new Player(1, "Иван"),
                        new Player(2, "Миша"), new Player(3, "Пётр")),
                List.of(), List.of());
        Screen screen = Screens.table(TEXTS, t);

        assertThat(screen.text()).isEqualTo("📊 Таблица\n\n"
                + "1. Константин Петров · 0 (0)"
                + "\n2. Иван · 0 (0)"
                + "\n3. Миша · 0 (0)"
                + "\n4. Пётр · 0 (0)"
                + "\n\n" + TABLE_NOTE);
        assertThat(covered(screen, screen.styles().get(0))).isEqualTo("📊 Таблица");
        assertThat(covered(screen, screen.styles().get(1))).isEqualTo("Константин Петров");
    }

    @Test
    void longNamesAreNotCutInTable() {
        Tournament t = tournament(Mode.AMERICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(new Player(0, "Константин Петров"), new Player(1, "Константин Петрович"),
                        new Player(2, "Иван"), new Player(3, "Миша")),
                List.of(), List.of());
        Screen screen = Screens.table(TEXTS, t);

        assertThat(screen.text())
                .contains("1. Константин Петров · 0 (0)")
                .contains("2. Константин Петрович · 0 (0)")
                .doesNotContain("…");
    }

    @Test
    void diffTextUsesUnicodeMinus() {
        Tournament t = tournament(Mode.AMERICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(new Player(0, "Иван"), new Player(1, "Пётр"),
                        new Player(2, "Саша"), new Player(3, "Миша")),
                List.of(),
                List.of(round(1, List.of(court1(new Score(21, 15))), List.of())));

        assertThat(Screens.table(TEXTS, t).text())
                .contains(" (+6)")
                .contains(" (−6)");
        assertThat(Screens.table(TEXTS, t).text()).doesNotContain(" (-6)");
    }

    private static final String MEXICANO_TABLE_NOTE = "В скобках — очки за сколько матчей и разница мячей";

    private static Tournament finishedMexicano() {
        return tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA, OLEG), List.of(),
                List.of(
                        round(1, List.of(new Match(1, new Pair(IVAN, PETR),
                                new Pair(SASHA, OLEG), new Score(15, 6))), List.of(MISHA)),
                        round(2, List.of(new Match(1, new Pair(IVAN, SASHA),
                                new Pair(PETR, OLEG), new Score(14, 7))), List.of(MISHA)),
                        round(3, List.of(new Match(1, new Pair(IVAN, OLEG),
                                new Pair(PETR, SASHA), new Score(13, 8))), List.of(MISHA)),
                        round(4, List.of(new Match(1, new Pair(IVAN, PETR),
                                new Pair(SASHA, OLEG), new Score(14, 7))), List.of(MISHA))));
    }

    private static final String ONE_MEXICANO_TABLE = "🥇 Иван · 14,0 (56 за 4, +28)"
            + "\n🥈 Пётр · 11,0 (44 за 4, +4)"
            + "\n🥉 Саша · 8,8 (35 за 4, −14)"
            + "\n4. Олег · 8,3 (33 за 4, −18)"
            + "\n5. Миша · — (ещё не играл)";

    @Test
    void mexicanoTableShowsAveragesMatchesAndUnplayedDash() {
        Screen screen = Screens.table(TEXTS, finishedMexicano());

        assertThat(screen.text()).isEqualTo(
                "📊 Таблица\n\n" + ONE_MEXICANO_TABLE + "\n\n" + MEXICANO_TABLE_NOTE);
        assertThat(texts(screen)).containsExactly("↩️ К раунду");
        assertThat(dataOf(screen)).containsExactly(CallbackData.back());
    }

    @Test
    void mexicanoResultsScreenShowsSameRowsUnderFinishTitle() {
        Screen screen = Screens.results(TEXTS, finishedMexicano());

        assertThat(screen.text()).isEqualTo(
                "🏆 Турнир завершён\n\n" + ONE_MEXICANO_TABLE + "\n\n" + MEXICANO_TABLE_NOTE);
        assertThat(texts(screen)).containsExactly("🎾 Новый турнир");
    }

    @Test
    void mexicanoTableStylesBoldTitleNamesAndAveragesOnly() {
        Screen screen = Screens.table(TEXTS, finishedMexicano());

        assertBoldFragments(screen, "📊 Таблица",
                "Иван", "14,0", "Пётр", "11,0", "Саша", "8,8", "Олег", "8,3", "Миша", "—");
        assertThat(covered(screen, screen.styles().get(screen.styles().size() - 1))).isEqualTo("—");
        assertThat(covered(screen, screen.styles().get(1)))
                .isEqualTo("Иван")
                .doesNotContain("🥇");
    }

    @Test
    void mexicanoTableWithoutFinishedRoundsShowsDashForEveryone() {
        Tournament t = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(null)), List.of())));

        assertThat(Screens.table(TEXTS, t).text()).isEqualTo("📊 Таблица\n\n"
                + "1. Иван · — (ещё не играл)"
                + "\n2. Пётр · — (ещё не играл)"
                + "\n3. Саша · — (ещё не играл)"
                + "\n4. Миша · — (ещё не играл)"
                + "\n\n" + MEXICANO_TABLE_NOTE);
    }

    private static final Texts EN = Texts.of(Language.EN);
    private static final Texts ES = Texts.of(Language.ES);

    @Test
    void roundScreensInEnglishAndSpanish() {
        Tournament mexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                List.of(IVAN, PETR, SASHA, MISHA, KOLYA),
                List.of(),
                List.of(round(2, List.of(court1(new Score(21, 15))), List.of(KOLYA))));

        Screen roundEn = Screens.round(EN, mexicano);
        assertThat(roundEn.text()).isEqualTo(
                "Round 2"
                        + "\n\nCourt 1\nИван + Пётр — Саша + Миша\nScore: 21:15"
                        + "\n\nResting: Коля");
        assertThat(texts(roundEn)).containsExactly(
                "✏️ Court 1", "📊 Standings", "🏁 Finish tournament",
                "📜 Played", "➡️ Next round");

        Screen roundEs = Screens.round(ES, mexicano);
        assertThat(roundEs.text()).isEqualTo(
                "Ronda 2"
                        + "\n\nPista 1\nИван + Пётр — Саша + Миша\nMarcador: 21:15"
                        + "\n\nDescansan: Коля");
        assertThat(texts(roundEs)).containsExactly(
                "✏️ Pista 1", "📊 Clasificación", "🏁 Terminar torneo",
                "📜 Jugadas", "➡️ Siguiente ronda");

        Tournament americano = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        assertThat(Screens.round(EN, americano).text()).isEqualTo(
                "Round 1 of 3"
                        + "\n\nCourt 1\nИван + Пётр — Саша + Миша\nScore: not entered");
        assertThat(Screens.round(ES, americano).text()).isEqualTo(
                "Ronda 1 de 3"
                        + "\n\nPista 1\nИван + Пётр — Саша + Миша\nMarcador: sin registrar");
    }

    @Test
    void scoreScreensInEnglishAndSpanish() {
        Tournament total = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament raceTo = americano(new Scoring(ScoringType.RACE_TO, 21), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));

        Screen totalEn = Screens.scoreTotal(EN, total, 1, 1);
        assertThat(totalEn.text()).isEqualTo(
                "Court 1\nИван + Пётр — Саша + Миша"
                        + "\n\nEnter the points for pair Иван + Пётр");
        assertThat(texts(totalEn).get(21)).isEqualTo("21");
        assertThat(texts(totalEn).get(22)).isEqualTo("↩️ Back to round");

        Screen totalEs = Screens.scoreTotal(ES, total, 1, 1);
        assertThat(totalEs.text()).isEqualTo(
                "Pista 1\nИван + Пётр — Саша + Миша"
                        + "\n\nEscribe los puntos de la pareja Иван + Пётр");
        assertThat(texts(totalEs).get(22)).isEqualTo("↩️ Volver a la ronda");

        Screen secondEn = Screens.scoreSecond(EN, raceTo, 1, 1);
        assertThat(secondEn.text()).isEqualTo(
                "Court 1\nИван + Пётр — Саша + Миша"
                        + "\n\nPair Иван + Пётр has 21."
                        + "\nEnter the points for pair Саша + Миша");

        Screen secondEs = Screens.scoreSecond(ES, raceTo, 1, 1);
        assertThat(secondEs.text()).isEqualTo(
                "Pista 1\nИван + Пётр — Саша + Миша"
                        + "\n\nLa pareja Иван + Пётр tiene 21."
                        + "\nEscribe los puntos de la pareja Саша + Миша");
        assertThat(texts(secondEs).get(21)).isEqualTo("↩️ Volver a la ronda");
    }

    @Test
    void tableScreensInEnglishAndSpanish() {
        Screen tableEn = Screens.table(EN, finishedOneMatch());
        assertThat(tableEn.text()).isEqualTo(
                "📊 Standings\n\n" + ONE_MATCH_TABLE + "\n\nIn parentheses: point difference");
        assertThat(texts(tableEn)).containsExactly("↩️ Back to round");
        assertBoldFragments(tableEn, "📊 Standings",
                "Иван", "21", "Пётр", "21", "Саша", "15", "Миша", "15");

        Screen tableEs = Screens.table(ES, finishedOneMatch());
        assertThat(tableEs.text()).isEqualTo(
                "📊 Clasificación\n\n" + ONE_MATCH_TABLE + "\n\nEntre paréntesis: diferencia de puntos");
        assertThat(texts(tableEs)).containsExactly("↩️ Volver a la ronda");
        assertBoldFragments(tableEs, "📊 Clasificación",
                "Иван", "21", "Пётр", "21", "Саша", "15", "Миша", "15");

        String enMexicano = "🥇 Иван · 14.0 (56 in 4, +28)"
                + "\n🥈 Пётр · 11.0 (44 in 4, +4)"
                + "\n🥉 Саша · 8.8 (35 in 4, −14)"
                + "\n4. Олег · 8.3 (33 in 4, −18)"
                + "\n5. Миша · — (not played yet)";
        Screen mexicanoEn = Screens.table(EN, finishedMexicano());
        assertThat(mexicanoEn.text()).isEqualTo(
                "📊 Standings\n\n" + enMexicano + "\n\nIn parentheses: points, matches and point difference");
        assertBoldFragments(mexicanoEn, "📊 Standings",
                "Иван", "14.0", "Пётр", "11.0", "Саша", "8.8", "Олег", "8.3", "Миша", "—");

        String esMexicano = "🥇 Иван · 14,0 (56 en 4, +28)"
                + "\n🥈 Пётр · 11,0 (44 en 4, +4)"
                + "\n🥉 Саша · 8,8 (35 en 4, −14)"
                + "\n4. Олег · 8,3 (33 en 4, −18)"
                + "\n5. Миша · — (aún no ha jugado)";
        Screen mexicanoEs = Screens.table(ES, finishedMexicano());
        assertThat(mexicanoEs.text()).isEqualTo(
                "📊 Clasificación\n\n" + esMexicano
                        + "\n\nEntre paréntesis: puntos, partidos y diferencia de puntos");
        assertBoldFragments(mexicanoEs, "📊 Clasificación",
                "Иван", "14,0", "Пётр", "11,0", "Саша", "8,8", "Олег", "8,3", "Миша", "—");

        assertThat(Screens.results(EN, finishedOneMatch()).text())
                .isEqualTo("🏆 Tournament finished\n\n" + ONE_MATCH_TABLE
                        + "\n\nIn parentheses: point difference");
        assertThat(Screens.results(ES, finishedOneMatch()).text())
                .isEqualTo("🏆 Torneo terminado\n\n" + ONE_MATCH_TABLE
                        + "\n\nEntre paréntesis: diferencia de puntos");
        assertThat(texts(Screens.results(EN, finishedOneMatch())))
                .containsExactly("🎾 New tournament");
        assertThat(texts(Screens.results(ES, finishedOneMatch())))
                .containsExactly("🎾 Torneo nuevo");
    }

    @Test
    void confirmFinishScreensInEnglishAndSpanish() {
        Tournament complete = americano(new Scoring(ScoringType.TOTAL, 21), schedule3(),
                List.of(round(3, List.of(court1(new Score(21, 15))), List.of())));
        assertThat(Screens.confirmFinish(EN, complete).text())
                .isEqualTo("Finish the tournament?");
        assertThat(texts(Screens.confirmFinish(EN, complete))).containsExactly("✅ Yes", "❌ No");
        assertThat(Screens.confirmFinish(ES, complete).text())
                .isEqualTo("¿Terminar el torneo?");
        assertThat(texts(Screens.confirmFinish(ES, complete))).containsExactly("✅ Sí", "❌ No");

        Tournament partialMexicano = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 21),
                twelvePlayers(), List.of(),
                List.of(round(3, List.of(court1(null), court2(new Score(11, 10)), court3(null)),
                        List.of())));
        assertThat(Screens.confirmFinish(EN, partialMexicano).text()).isEqualTo(
                "Finish the tournament? Entered scores of round 3 will count."
                        + "\n\nWithout a score, not counted: court 1, court 3");
        assertThat(Screens.confirmFinish(ES, partialMexicano).text()).isEqualTo(
                "¿Terminar el torneo? Los marcadores introducidos de la ronda 3 se contarán."
                        + "\n\nSin marcador, no se cuentan: pista 1, pista 3");

        Tournament partialAmericano = tournament(Mode.AMERICANO, new Scoring(ScoringType.TOTAL, 21),
                twelvePlayers(), schedule3(),
                List.of(round(3, List.of(
                        court1(new Score(11, 10)),
                        court2(new Score(14, 7)),
                        court3(null)), List.of())));
        assertThat(Screens.confirmFinish(EN, partialAmericano).text()).isEqualTo(
                "Finish the tournament? Round 3 is incomplete and will not count."
                        + "\n\nThese scores will be lost:"
                        + "\nCourt 1: Иван + Пётр — Саша + Миша, 11:10"
                        + "\nCourt 2: Олег + Антон — Максим + Дима, 14:7");
        assertThat(Screens.confirmFinish(ES, partialAmericano).text()).isEqualTo(
                "¿Terminar el torneo? La ronda 3 está incompleta y no se contará."
                        + "\n\nSe perderán estos marcadores:"
                        + "\nPista 1: Иван + Пётр — Саша + Миша, 11:10"
                        + "\nPista 2: Олег + Антон — Максим + Дима, 14:7");
    }

    @Test
    void everyScreenButtonDataFitsTelegramLimit() {
        for (Screen screen : allScreens()) {
            for (Button button : buttons(screen)) {
                assertThat(button.data().getBytes(StandardCharsets.UTF_8).length)
                        .as("data of button %s on screen %s", button.text(), screen.text().lines().findFirst().orElse(""))
                        .isLessThanOrEqualTo(64);
            }
        }
    }

    private static List<Screen> allScreens() {
        List<String> manyNames = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            manyNames.add("Игрок с длинным именем №" + i);
        }
        Tournament total63 = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 63),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament raceTo63 = tournament(Mode.AMERICANO, new Scoring(ScoringType.RACE_TO, 63),
                List.of(IVAN, PETR, SASHA, MISHA), schedule3(),
                List.of(round(1, List.of(court1(null)), List.of())));
        Tournament total63Done = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 63),
                List.of(IVAN, PETR, SASHA, MISHA), List.of(),
                List.of(round(1, List.of(court1(new Score(63, 0))), List.of()),
                        round(2, List.of(court1(new Score(40, 23))), List.of())));
        Tournament raceTo63Done = tournament(Mode.AMERICANO, new Scoring(ScoringType.RACE_TO, 63),
                List.of(IVAN, PETR, SASHA, MISHA), schedule3(),
                List.of(round(1, List.of(court1(new Score(63, 5))), List.of()),
                        round(2, List.of(court1(new Score(63, 9))), List.of())));
        Tournament twoCourtsDone = tournament(Mode.MEXICANO, new Scoring(ScoringType.TOTAL, 63),
                List.of(IVAN, PETR, SASHA, MISHA, OLEG, ANTON, MAXIM, DIMA), List.of(),
                List.of(round(1, List.of(
                        court1(new Score(63, 0)), court2(new Score(31, 32))), List.of())));
        List<Round> plan5 = schedule5();
        Tournament futureAmericano = americano5(new Scoring(ScoringType.TOTAL, 21), plan5,
                List.of(new Round(1, List.of(court1(new Score(21, 15))), List.of(OLEG))));
        return List.of(
                Screens.chooseLanguage(TEXTS),
                Screens.chooseLanguage(EN),
                Screens.chooseMode(TEXTS),
                Screens.chooseMode(ES),
                Screens.chooseScoring(TEXTS),
                Screens.choosePoints(TEXTS, ScoringType.RACE_TO),
                Screens.choosePoints(TEXTS, ScoringType.TOTAL),
                Screens.enterPoints(TEXTS),
                Screens.chooseCourts(TEXTS),
                Screens.enterPlayers(TEXTS, List.of()),
                Screens.enterPlayers(TEXTS, FOUR_NAMES),
                Screens.enterPlayers(TEXTS, manyNames),
                Screens.removePlayer(TEXTS, manyNames),
                Screens.confirmFinish(TEXTS, total63),
                Screens.confirmRestart(TEXTS),
                Screens.round(TEXTS, total63),
                Screens.round(TEXTS, raceTo63),
                Screens.scoreTotal(TEXTS, total63, 1, 1),
                Screens.scoreFirst(TEXTS, raceTo63, 1, 1),
                Screens.scoreSecond(TEXTS, raceTo63, 1, 1),
                Screens.correctRound(TEXTS, twoCourtsDone, 1),
                Screens.correctTotal(TEXTS, total63Done, 1, 1),
                Screens.correctFirst(TEXTS, raceTo63Done, 1, 1),
                Screens.correctSecond(TEXTS, raceTo63Done, 1, 1),
                Screens.table(TEXTS, total63),
                Screens.results(TEXTS, total63),
                Screens.resultsCaption(TEXTS, total63),
                Screens.finished(TEXTS),
                RoundLists.historyScreen(TEXTS, RoundLists.historyPages(TEXTS, finishedOneMatch()), 1),
                RoundLists.futureScreen(TEXTS, futureAmericano, RoundLists.futurePages(TEXTS, futureAmericano), 1));
    }
}
