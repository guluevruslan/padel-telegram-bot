package padel.bot;

import org.junit.jupiter.api.Test;
import padel.domain.Mode;
import padel.domain.Scoring;
import padel.domain.ScoringType;
import padel.domain.Tournament;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.ChatSession;
import padel.session.Phase;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SetupHandlerTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final String NOT_OWNER = TEXTS.get("answer.notOwner");
    private static final String STALE = TEXTS.get("answer.stale");

    private static final long CHAT = 100L;
    private static final long OTHER_CHAT = 200L;
    private static final long OWNER = 1L;
    private static final long OTHER = 2L;
    private static final int MESSAGE = 77;

    private static final String POINTS_HINT_RACE = "N — целое число от 5 до 63. Введите N ещё раз.";
    private static final String POINTS_HINT_TOTAL = "N — нечётное целое число от 5 до 63. Введите N ещё раз.";

    private final FakeGateway gateway = new FakeGateway();
    private final InMemorySessionRepository repository = new InMemorySessionRepository();
    private final BotController controller = new BotController(repository, gateway, new Random(2026));
    private int callbacks;

    private void text(long userId, String message) {
        controller.onText(CHAT, userId, message);
    }

    private String press(long userId, String data) {
        int before = gateway.answered().size();
        String callbackId = "cb" + ++callbacks;
        controller.onCallback(CHAT, userId, MESSAGE, callbackId, data);
        assertThat(gateway.answered())
                .as("exactly one answer for press %s", data)
                .hasSize(before + 1);
        FakeGateway.Answered answer = gateway.answered().get(before);
        assertThat(answer.callbackId()).isEqualTo(callbackId);
        return answer.text();
    }

    private ChatSession session() {
        return repository.find(CHAT).orElseThrow();
    }

    private void toPlayersStep() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        press(OWNER, CallbackData.scoring(ScoringType.RACE_TO));
        press(OWNER, CallbackData.points(16));
        press(OWNER, CallbackData.courts(1));
        assertThat(session().phase()).isEqualTo(Phase.ENTER_PLAYERS);
    }

    private void toPlaying() {
        toPlayersStep();
        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        press(OWNER, CallbackData.start());
        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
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
    void firstStartAsksForLanguageWithOneButtonPerRow() {
        text(OWNER, "/start");

        assertThat(gateway.sent()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseLanguage(TEXTS));
        assertThat(gateway.lastScreen().text())
                .isEqualTo("Выберите язык / Choose language / Elige idioma");
        assertThat(gateway.lastScreen().rows()).extracting(List::size).containsExactly(1, 1, 1);
        assertThat(texts(gateway.lastScreen()))
                .containsExactly("🇷🇺 Русский", "🇬🇧 English", "🇪🇸 Español");
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_LANGUAGE);
        assertThat(session().ownerId()).isEqualTo(OWNER);
        assertThat(session().language()).isNull();
        assertThat(session().names()).isEmpty();
        assertThat(repository.saves()).isEqualTo(1);
    }

    @Test
    void choosingLanguageTurnsMessageIntoModeScreenOnThatLanguage() {
        text(OWNER, "/start");
        int sentBefore = gateway.sent().size();

        assertThat(press(OWNER, CallbackData.LANGUAGE_EN)).isNull();

        assertThat(gateway.sent()).hasSize(sentBefore);
        assertThat(gateway.edited()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.EN)));
        assertThat(gateway.lastScreen().text()).isEqualTo("Choose the tournament mode.");
        assertThat(session().language()).isEqualTo(Language.EN);
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
    }

    @Test
    void repeatedStartOnLanguagePhaseShowsChoiceAgain() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_ES);
        text(OWNER, "/start");

        assertThat(session().language()).isEqualTo(Language.ES);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.ES)));

        repository.save(session().withPhase(Phase.CHOOSE_LANGUAGE));
        text(OWNER, "/start");

        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseLanguage(Texts.of(Language.ES)));
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_LANGUAGE);
    }

    @Test
    void oldSessionWithoutLanguageSpeaksRussianAndDoesNotAskLanguage() {
        repository.save(new ChatSession(CHAT, OWNER, Phase.CHOOSE_MODE,
                null, null, null, null, List.of(), null, null));

        text(OWNER, "/start");

        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().language()).isNull();
    }

    @Test
    void startWithBotNameBehavesLikeStart() {
        controller.onText(CHAT, OWNER, "/start");
        controller.onText(OTHER_CHAT, OWNER, "/start@MyBot");

        assertThat(gateway.sent()).hasSize(2);
        assertThat(gateway.sent().get(0).screen()).isEqualTo(Screens.chooseLanguage(TEXTS));
        assertThat(gateway.sent().get(1).screen()).isEqualTo(Screens.chooseLanguage(TEXTS));
        assertThat(repository.find(OTHER_CHAT).orElseThrow().phase()).isEqualTo(Phase.CHOOSE_LANGUAGE);
    }

    @Test
    void startDuringTournamentAsksOwnerForConfirmation() {
        toPlaying();
        int sentBefore = gateway.sent().size();

        text(OWNER, "/start");
        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.confirmRestart(TEXTS));

        text(OWNER, "/start@MyBot");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.confirmRestart(TEXTS));

        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
        assertThat(session().tournament()).isNotNull();
    }

    @Test
    void foreignStartIsRejected() {
        toPlaying();
        ChatSession before = session();
        int sentBefore = gateway.sent().size();
        int savesBefore = repository.saves();
        Screen notOwner = new Screen(NOT_OWNER, List.of(), false);

        text(OTHER, "/start");
        text(OTHER, "/start@MyBot");

        assertThat(gateway.sent()).hasSize(sentBefore + 2);
        assertThat(gateway.sent().get(sentBefore).screen()).isEqualTo(notOwner);
        assertThat(gateway.sent().get(sentBefore + 1).screen()).isEqualTo(notOwner);
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(session().ownerId()).isEqualTo(OWNER);
        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
    }

    @Test
    void foreignStartDuringSetupIsRejected() {
        toPlayersStep();
        ChatSession before = session();
        int sentBefore = gateway.sent().size();
        int savesBefore = repository.saves();

        text(OTHER, "/start");

        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.lastScreen())
                .isEqualTo(new Screen(NOT_OWNER, List.of(), false));
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void anyoneCanStartAfterFinal() {
        toPlaying();
        repository.save(session().withPhase(Phase.FINISHED));
        int sentBefore = gateway.sent().size();

        text(OTHER, "/start");

        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().ownerId()).isEqualTo(OTHER);
        assertThat(session().tournament()).isNull();
        assertThat(session().names()).isEmpty();
    }

    @Test
    void startDuringSetupRestartsSetup() {
        toPlayersStep();
        text(OWNER, "Иван");
        int sentBefore = gateway.sent().size();
        int savesBefore = repository.saves();

        text(OWNER, "/start");

        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().ownerId()).isEqualTo(OWNER);
        assertThat(session().mode()).isNull();
        assertThat(session().scoringType()).isNull();
        assertThat(session().points()).isNull();
        assertThat(session().courts()).isNull();
        assertThat(session().names()).isEmpty();
        assertThat(repository.saves()).isEqualTo(savesBefore + 1);
    }

    @Test
    void fullFlowToFirstRoundWithRaceTo() {
        text(OWNER, "/start");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseLanguage(TEXTS));
        assertThat(press(OWNER, CallbackData.LANGUAGE_RU)).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));

        assertThat(press(OWNER, CallbackData.mode(Mode.AMERICANO))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseScoring(TEXTS));

        assertThat(press(OWNER, CallbackData.scoring(ScoringType.RACE_TO))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.choosePoints(TEXTS, ScoringType.RACE_TO));

        assertThat(press(OWNER, CallbackData.points(16))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseCourts(TEXTS));

        assertThat(press(OWNER, CallbackData.courts(2))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, List.of()));

        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        assertThat(session().names()).containsExactly("Иван", "Пётр", "Саша", "Миша");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, session().names()));

        assertThat(press(OWNER, CallbackData.start())).isNull();

        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
        Tournament tournament = session().tournament();
        assertThat(tournament).isNotNull();
        assertThat(tournament.mode()).isEqualTo(Mode.AMERICANO);
        assertThat(tournament.scoring()).isEqualTo(new Scoring(ScoringType.RACE_TO, 16));
        assertThat(tournament.courts()).isEqualTo(2);
        assertThat(tournament.rounds()).hasSize(1);
        assertThat(tournament.rounds().get(0).number()).isEqualTo(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament));
        assertThat(repository.saves()).isEqualTo(8);
    }

    @Test
    void fullFlowToFirstRoundWithTotalAndOtherPoints() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.MEXICANO));
        press(OWNER, CallbackData.scoring(ScoringType.TOTAL));

        assertThat(press(OWNER, CallbackData.pointsOther())).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPoints(TEXTS));
        assertThat(session().phase()).isEqualTo(Phase.ENTER_POINTS);

        text(OWNER, "21");
        assertThat(session().points()).isEqualTo(21);
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_COURTS);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseCourts(TEXTS));

        press(OWNER, CallbackData.courts(1));
        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        press(OWNER, CallbackData.start());

        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
        Tournament tournament = session().tournament();
        assertThat(tournament).isNotNull();
        assertThat(tournament.mode()).isEqualTo(Mode.MEXICANO);
        assertThat(tournament.scoring()).isEqualTo(new Scoring(ScoringType.TOTAL, 21));
        assertThat(tournament.rounds()).hasSize(1);
        assertThat(tournament.rounds().get(0).number()).isEqualTo(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament));
    }

    @Test
    void invalidPointsGiveHintAndKeepPhase() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        press(OWNER, CallbackData.scoring(ScoringType.RACE_TO));
        press(OWNER, CallbackData.pointsOther());
        int savesBefore = repository.saves();

        text(OWNER, "abc");
        assertThat(gateway.lastScreen().text()).isEqualTo(POINTS_HINT_RACE);
        assertThat(gateway.lastScreen().forceReply()).isTrue();

        text(OWNER, "4");
        assertThat(gateway.lastScreen().text()).isEqualTo(POINTS_HINT_RACE);

        text(OWNER, "64");
        assertThat(gateway.lastScreen().text()).isEqualTo(POINTS_HINT_RACE);

        assertThat(session().phase()).isEqualTo(Phase.ENTER_POINTS);
        assertThat(session().points()).isNull();
        assertThat(repository.saves()).isEqualTo(savesBefore);

        text(OWNER, "21");
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_COURTS);
        assertThat(session().points()).isEqualTo(21);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseCourts(TEXTS));
    }

    @Test
    void totalRejectsEvenPoints() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        press(OWNER, CallbackData.scoring(ScoringType.TOTAL));
        press(OWNER, CallbackData.pointsOther());

        text(OWNER, "20");
        assertThat(gateway.lastScreen().text()).isEqualTo(POINTS_HINT_TOTAL);
        assertThat(session().phase()).isEqualTo(Phase.ENTER_POINTS);
        assertThat(session().points()).isNull();

        text(OWNER, "15");
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_COURTS);
        assertThat(session().points()).isEqualTo(15);
    }

    @Test
    void buttonWithInvalidPointsGivesHint() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        press(OWNER, CallbackData.scoring(ScoringType.TOTAL));

        String answer = press(OWNER, CallbackData.points(16));

        assertThat(answer).isEqualTo(POINTS_HINT_TOTAL);
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_POINTS);
        assertThat(session().points()).isNull();
    }

    @Test
    void nameListIsAddedAsWholeBatchWithExplanations() {
        toPlayersStep();
        text(OWNER, "Иван");
        assertThat(session().names()).containsExactly("Иван");

        String longName = "Игрок с именем длиннее тридцати символов";
        text(OWNER, "\nПётр\n  \nиван\n" + longName + "\nСаша\nМиша");

        assertThat(session().names()).containsExactly("Иван", "Пётр", "Саша", "Миша");
        String rejections = "Имя «иван» не добавлено: уже есть в списке."
                + "\nИмя «Игрок с именем длиннее тридцат…» не добавлено: не длиннее 30 символов.";
        String screenText = "👥 Игроки: 4"
                + "\n\n1. Иван\n2. Пётр\n3. Саша\n4. Миша"
                + "\n\nОтправьте ещё имена или нажмите «▶️ Начать».";
        assertThat(gateway.lastScreen().text()).isEqualTo(rejections + "\n\n" + screenText);

        int offset = rejections.length() + "\n\n".length();
        assertThat(gateway.lastScreen().styles()).hasSize(1);
        TextStyle style = gateway.lastScreen().styles().get(0);
        assertThat(style.kind()).isEqualTo(TextStyle.Kind.BOLD);
        assertThat(gateway.lastScreen().text().substring(style.offset(), style.offset() + style.length()))
                .isEqualTo("👥 Игроки: 4");
        assertThat(style.offset()).isEqualTo(offset);
    }

    @Test
    void exampleFromHintSentAsOneMessageAddsThreePlayers() {
        toPlayersStep();

        text(OWNER, "Иван\nПётр К.\nАнна");

        assertThat(session().names()).containsExactly("Иван", "Пётр К.", "Анна");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, session().names()));
    }

    @Test
    void longMessageGivesResponseWithinTelegramLimit() {
        toPlayersStep();
        StringBuilder message = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            if (i > 0) {
                message.append('\n');
            }
            message.append("Игрок".repeat(20));
        }

        text(OWNER, message.toString());

        assertThat(session().names()).isEmpty();
        assertThat(gateway.lastScreen().text().length()).isLessThanOrEqualTo(4096);
        assertThat(gateway.lastScreen().text())
                .contains("не длиннее 30 символов")
                .contains("и ещё 195")
                .doesNotContain("и ещё 196");
    }

    @Test
    void playersBeyondSixteenAreNotAdded() {
        toPlayersStep();
        List<String> many = new ArrayList<>();
        for (int i = 1; i <= 18; i++) {
            many.add("Игрок" + i);
        }

        text(OWNER, String.join("\n", many));

        assertThat(session().names()).hasSize(16);
        assertThat(session().names()).startsWith("Игрок1").endsWith("Игрок16");
        assertThat(gateway.lastScreen().text())
                .contains("Имя «Игрок17» не добавлено: игроков может быть не больше 16.")
                .contains("Имя «Игрок18» не добавлено: игроков может быть не больше 16.");
    }

    @Test
    void otherPointsAsksForTextInNewMessage() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        press(OWNER, CallbackData.scoring(ScoringType.RACE_TO));
        int sentBefore = gateway.sent().size();
        int editedBefore = gateway.edited().size();

        assertThat(press(OWNER, CallbackData.pointsOther())).isNull();

        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPoints(TEXTS));
        assertThat(gateway.lastScreen().forceReply()).isTrue();
        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.edited()).hasSize(editedBefore);
    }

    @Test
    void chooseCourtsWithEmptyPlayersAsksForNamesInNewMessage() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        press(OWNER, CallbackData.scoring(ScoringType.RACE_TO));
        press(OWNER, CallbackData.points(16));
        int sentBefore = gateway.sent().size();
        int editedBefore = gateway.edited().size();

        assertThat(press(OWNER, CallbackData.courts(1))).isNull();

        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, List.of()));
        assertThat(gateway.lastScreen().forceReply()).isTrue();
        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.edited()).hasSize(editedBefore);
    }

    @Test
    void removingLastPlayerAsksForNamesInNewMessage() {
        toPlayersStep();
        text(OWNER, "Иван");
        press(OWNER, CallbackData.remove());
        int sentBefore = gateway.sent().size();
        int editedBefore = gateway.edited().size();

        assertThat(press(OWNER, CallbackData.removePlayer(0, 1))).isNull();

        assertThat(session().names()).isEmpty();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, List.of()));
        assertThat(gateway.lastScreen().forceReply()).isTrue();
        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.edited()).hasSize(editedBefore);
    }

    @Test
    void editingWithForceReplyScreenIsRejected() {
        assertThatThrownBy(() -> gateway.edit(CHAT, MESSAGE, Screens.enterPoints(TEXTS)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void removePlayerRecalculatesStartButton() {
        toPlayersStep();
        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        assertThat(texts(gateway.lastScreen())).contains("▶️ Начать");

        press(OWNER, CallbackData.remove());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.removePlayer(TEXTS, session().names()));

        assertThat(press(OWNER, CallbackData.removePlayer(2, 4))).isNull();
        assertThat(session().names()).containsExactly("Иван", "Пётр", "Миша");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, session().names()));
        assertThat(texts(gateway.lastScreen()))
                .contains("❌ Удалить игрока")
                .doesNotContain("▶️ Начать");

        text(OWNER, "Олег");
        assertThat(texts(gateway.lastScreen()))
                .contains("❌ Удалить игрока")
                .contains("▶️ Начать");
        assertThat(dataOf(gateway.lastScreen())).contains(CallbackData.start());
    }

    @Test
    void startWithThreePlayersDoesNotStartTournament() {
        toPlayersStep();
        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        press(OWNER, CallbackData.remove());
        press(OWNER, CallbackData.removePlayer(0, 4));
        assertThat(session().names()).hasSize(3);
        int savesBefore = repository.saves();

        String answer = press(OWNER, CallbackData.start());

        assertThat(answer).isEqualTo(STALE);
        assertThat(session().phase()).isEqualTo(Phase.ENTER_PLAYERS);
        assertThat(session().tournament()).isNull();
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void removeButtonCarriesIndexAndListSize() {
        toPlayersStep();
        text(OWNER, "Аня\nБорис\nВика\nГлеб");
        press(OWNER, CallbackData.remove());

        assertThat(dataOf(gateway.lastScreen())).containsExactly(
                "remove_player:0:4", "remove_player:1:4", "remove_player:2:4", "remove_player:3:4", "back");

        assertThat(press(OWNER, "remove_player:0:4")).isNull();
        assertThat(session().names()).containsExactly("Борис", "Вика", "Глеб");
    }

    @Test
    void doublePressOnRemoveDeletesOnlyOnePlayer() {
        toPlayersStep();
        text(OWNER, "Аня\nБорис\nВика\nГлеб");
        press(OWNER, CallbackData.remove());

        assertThat(press(OWNER, "remove_player:0:4")).isNull();
        assertThat(session().names()).containsExactly("Борис", "Вика", "Глеб");
        int savesBefore = repository.saves();

        String answer = press(OWNER, "remove_player:0:4");

        assertThat(answer).isEqualTo(STALE);
        assertThat(session().names()).containsExactly("Борис", "Вика", "Глеб");
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void removeWithWrongListSizeDeletesNobody() {
        toPlayersStep();
        text(OWNER, "Аня\nБорис\nВика\nГлеб");

        String answer = press(OWNER, "remove_player:1:5");

        assertThat(answer).isEqualTo(STALE);
        assertThat(session().names()).containsExactly("Аня", "Борис", "Вика", "Глеб");
    }

    @Test
    void backOnRemoveScreenReturnsToPlayerList() {
        toPlayersStep();
        text(OWNER, "Аня\nБорис\nВика\nГлеб");
        press(OWNER, CallbackData.remove());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.removePlayer(TEXTS, session().names()));

        assertThat(press(OWNER, CallbackData.back())).isNull();

        assertThat(gateway.lastScreen()).isEqualTo(Screens.enterPlayers(TEXTS, session().names()));
        assertThat(session().names()).containsExactly("Аня", "Борис", "Вика", "Глеб");
        assertThat(texts(gateway.lastScreen())).contains("▶️ Начать");
    }

    @Test
    void foreignPressesGetOwnerAnswerAndForeignTextIsIgnored() {
        toPlayersStep();
        text(OWNER, "Иван\nПётр");
        ChatSession before = session();
        int sentBefore = gateway.sent().size();
        int editedBefore = gateway.edited().size();
        int savesBefore = repository.saves();

        String answer = press(OTHER, CallbackData.remove());

        assertThat(answer).isEqualTo(NOT_OWNER);
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(gateway.sent()).hasSize(sentBefore);
        assertThat(gateway.edited()).hasSize(editedBefore);

        text(OTHER, "Саша");
        text(OTHER, "21");

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(gateway.sent()).hasSize(sentBefore);
        assertThat(gateway.edited()).hasSize(editedBefore);
    }

    @Test
    void everyPressGetsExactlyOneAnswer() {
        text(OWNER, "/start");

        assertThat(press(OWNER, CallbackData.LANGUAGE_RU)).isNull();
        assertThat(press(OWNER, CallbackData.mode(Mode.AMERICANO))).isNull();
        assertThat(press(OTHER, CallbackData.scoring(ScoringType.TOTAL)))
                .isEqualTo(NOT_OWNER);
        assertThat(press(OWNER, CallbackData.start())).isEqualTo(STALE);
        assertThat(press(OWNER, "remove_player:0:5")).isEqualTo(STALE);
        assertThat(press(OWNER, "кнопка:мусор")).isEqualTo(STALE);

        assertThat(gateway.answers()).hasSize(6);
        assertThat(gateway.answers().get(0)).isNull();
        assertThat(gateway.answers().get(1)).isNull();
        assertThat(gateway.answers().get(2)).isEqualTo(NOT_OWNER);
        assertThat(gateway.answers().get(3)).isEqualTo(STALE);
        assertThat(gateway.answers().get(4)).isEqualTo(STALE);
        assertThat(gateway.answers().get(5)).isEqualTo(STALE);
    }

    @Test
    void everyChangeIsSavedToRepository() {
        text(OWNER, "/start");
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_LANGUAGE);
        assertThat(repository.saves()).isEqualTo(1);

        press(OWNER, CallbackData.LANGUAGE_RU);
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(repository.saves()).isEqualTo(2);

        press(OWNER, CallbackData.mode(Mode.MEXICANO));
        assertThat(session().mode()).isEqualTo(Mode.MEXICANO);
        assertThat(repository.saves()).isEqualTo(3);

        press(OWNER, CallbackData.scoring(ScoringType.TOTAL));
        assertThat(session().scoringType()).isEqualTo(ScoringType.TOTAL);
        assertThat(repository.saves()).isEqualTo(4);

        press(OWNER, CallbackData.pointsOther());
        assertThat(session().phase()).isEqualTo(Phase.ENTER_POINTS);
        assertThat(repository.saves()).isEqualTo(5);

        text(OWNER, "15");
        assertThat(session().points()).isEqualTo(15);
        assertThat(repository.saves()).isEqualTo(6);

        press(OWNER, CallbackData.courts(2));
        assertThat(session().courts()).isEqualTo(2);
        assertThat(repository.saves()).isEqualTo(7);

        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        assertThat(session().names()).hasSize(4);
        assertThat(repository.saves()).isEqualTo(8);

        press(OWNER, CallbackData.remove());
        assertThat(repository.saves()).isEqualTo(8);

        press(OWNER, CallbackData.removePlayer(0, 4));
        assertThat(session().names()).containsExactly("Пётр", "Саша", "Миша");
        assertThat(repository.saves()).isEqualTo(9);

        text(OWNER, "Иван");
        assertThat(session().names()).hasSize(4);
        assertThat(repository.saves()).isEqualTo(10);

        press(OWNER, CallbackData.start());
        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
        assertThat(session().tournament()).isNotNull();
        assertThat(repository.saves()).isEqualTo(11);
    }

    @Test
    void editsReplaceThePressedMessage() {
        toPlayersStep();

        assertThat(gateway.edited()).isNotEmpty();
        for (FakeGateway.Edited edit : gateway.edited()) {
            assertThat(edit.chatId()).isEqualTo(CHAT);
            assertThat(edit.messageId()).isEqualTo(MESSAGE);
        }
    }

    @Test
    void restartYesStartsNewSetup() {
        toPlaying();
        text(OWNER, "/start");

        assertThat(press(OWNER, CallbackData.restartYes())).isNull();

        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().ownerId()).isEqualTo(OWNER);
        assertThat(session().tournament()).isNull();
        assertThat(session().names()).isEmpty();
    }

    @Test
    void restartNoReturnsToCurrentRound() {
        toPlaying();
        Tournament tournament = session().tournament();
        text(OWNER, "/start");

        assertThat(press(OWNER, CallbackData.restartNo())).isNull();

        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament));
        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
        assertThat(session().tournament()).isEqualTo(tournament);
    }

    @Test
    void foreignPressOnRestartConfirmationIsRejected() {
        toPlaying();
        text(OWNER, "/start");
        ChatSession before = session();

        String answer = press(OTHER, CallbackData.restartYes());

        assertThat(answer).isEqualTo(NOT_OWNER);
        assertThat(session()).isEqualTo(before);
    }

    @Test
    void staleSetupButtonDuringTournamentChangesNothing() {
        toPlaying();
        ChatSession before = session();
        int savesBefore = repository.saves();

        String answer = press(OWNER, CallbackData.start());

        assertThat(answer).isEqualTo(STALE);
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void startDuringSetupKeepsLanguage() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_EN);

        text(OWNER, "/start");

        assertThat(session().language()).isEqualTo(Language.EN);
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.EN)));
    }

    @Test
    void startAfterFinalKeepsLanguage() {
        toPlaying();
        repository.save(session().withLanguage(Language.ES).withPhase(Phase.FINISHED));

        text(OTHER, "/start");

        assertThat(session().language()).isEqualTo(Language.ES);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.ES)));
    }

    @Test
    void confirmedRestartKeepsLanguage() {
        toPlaying();
        repository.save(session().withLanguage(Language.EN));
        text(OWNER, "/start");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.confirmRestart(Texts.of(Language.EN)));

        assertThat(press(OWNER, CallbackData.restartYes())).isNull();

        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().language()).isEqualTo(Language.EN);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.EN)));
    }

    @Test
    void languageButtonWorksOnlyOnModeScreen() {
        Texts en = Texts.of(Language.EN);
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_EN);
        assertThat(press(OWNER, CallbackData.LANGUAGE)).isNull();
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_LANGUAGE);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseLanguage(en));

        press(OWNER, CallbackData.LANGUAGE_EN);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));
        assertThat(press(OWNER, CallbackData.LANGUAGE)).isEqualTo(en.get("answer.stale"));
        press(OWNER, CallbackData.scoring(ScoringType.RACE_TO));
        assertThat(press(OWNER, CallbackData.LANGUAGE)).isEqualTo(en.get("answer.stale"));
        press(OWNER, CallbackData.points(16));
        press(OWNER, CallbackData.courts(1));
        assertThat(press(OWNER, CallbackData.LANGUAGE)).isEqualTo(en.get("answer.stale"));

        assertThat(press(OTHER, CallbackData.LANGUAGE)).isEqualTo(en.get("answer.notOwner"));

        text(OWNER, "Иван\nПётр\nСаша\nМиша");
        press(OWNER, CallbackData.start());
        assertThat(press(OWNER, CallbackData.LANGUAGE)).isEqualTo(en.get("answer.stale"));
        assertThat(session().language()).isEqualTo(Language.EN);
    }

    @Test
    void staleAndNotOwnerAnswersComeFromChatTextsInEnAndEs() {
        for (Language language : List.of(Language.EN, Language.ES)) {
            Texts texts = Texts.of(language);
            repository.delete(CHAT);
            text(OWNER, "/start");
            press(OWNER, language == Language.EN ? CallbackData.LANGUAGE_EN : CallbackData.LANGUAGE_ES);

            assertThat(press(OTHER, CallbackData.mode(Mode.AMERICANO)))
                    .as("foreign press on %s", language)
                    .isEqualTo(texts.get("answer.notOwner"));
            press(OWNER, CallbackData.mode(Mode.AMERICANO));
            assertThat(press(OWNER, CallbackData.start()))
                    .as("stale press on %s", language)
                    .isEqualTo(texts.get("answer.stale"));
            controller.onText(CHAT, OTHER, "/start");
            assertThat(gateway.lastScreen().text())
                    .as("foreign /start on %s", language)
                    .isEqualTo(texts.get("answer.notOwner"));
        }
    }

    @Test
    void languageChoiceButtonsOutsideLanguagePhaseAreStale() {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(Mode.AMERICANO));

        assertThat(press(OWNER, CallbackData.LANGUAGE_EN)).isEqualTo(STALE);
        assertThat(session().language()).isEqualTo(Language.RU);
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_SCORING);
    }
}
