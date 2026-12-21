package padel.bot;

import org.junit.jupiter.api.Test;
import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.ScoringType;
import padel.domain.Standing;
import padel.domain.Standings;
import padel.domain.Tournament;
import padel.engine.TournamentService;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.ChatSession;
import padel.session.Phase;
import padel.storage.SessionRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class PlayHandlerTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final String NOT_OWNER = TEXTS.get("answer.notOwner");
    private static final String STALE = TEXTS.get("answer.stale");

    private static final long CHAT = 100L;
    private static final long OWNER = 1L;
    private static final long OTHER = 2L;
    private static final int MESSAGE = 77;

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

    private Tournament tournament() {
        return session().tournament();
    }

    private Round currentRound() {
        List<Round> rounds = tournament().rounds();
        return rounds.get(rounds.size() - 1);
    }

    private Score scoreOf(int round, int court) {
        for (Round candidate : tournament().rounds()) {
            if (candidate.number() == round) {
                for (Match match : candidate.matches()) {
                    if (match.court() == court) {
                        return match.score();
                    }
                }
            }
        }
        return null;
    }

    private void toPlaying(Mode mode, ScoringType type, int points, int courts, String... names) {
        text(OWNER, "/start");
        press(OWNER, CallbackData.LANGUAGE_RU);
        press(OWNER, CallbackData.mode(mode));
        press(OWNER, CallbackData.scoring(type));
        press(OWNER, CallbackData.points(points));
        press(OWNER, CallbackData.courts(courts));
        text(OWNER, String.join("\n", names));
        press(OWNER, CallbackData.start());
        assertThat(session().phase()).isEqualTo(Phase.PLAYING);
    }

    private void scoreAllCourts(int first, int second) {
        Round round = currentRound();
        for (Match match : round.matches()) {
            assertThat(press(OWNER, CallbackData.score(round.number(), match.court(), first, second)))
                    .isNull();
        }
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
    void totalChoiceFourteenForFirstPairSavesFourteenToSeven() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        Tournament before = tournament();

        press(OWNER, CallbackData.edit(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreTotal(TEXTS, before, 1, 1));
        assertThat(dataOf(gateway.lastScreen())).contains("score:1:1:14:7");

        assertThat(press(OWNER, "score:1:1:14:7")).isNull();

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void raceToFirstPairLossRecordsScoreInOnePress() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        Tournament before = tournament();

        press(OWNER, CallbackData.edit(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreFirst(TEXTS, before, 1, 1));
        assertThat(dataOf(gateway.lastScreen())).contains("score:1:1:0:16");

        assertThat(press(OWNER, "score:1:1:0:16")).isNull();

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(0, 16));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void raceToFirstPairWinRecordsScoreInTwoPresses() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        Tournament before = tournament();
        int savesBefore = repository.saves();

        press(OWNER, CallbackData.edit(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreFirst(TEXTS, before, 1, 1));
        assertThat(dataOf(gateway.lastScreen())).contains("first_won:1:1");

        assertThat(press(OWNER, CallbackData.firstWon(1, 1))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreSecond(TEXTS, before, 1, 1));
        assertThat(scoreOf(1, 1)).isNull();
        assertThat(repository.saves()).isEqualTo(savesBefore);

        assertThat(press(OWNER, "score:1:1:16:15")).isNull();

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(16, 15));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void raceToFirstPairWinWithoutLoserPointsSavesZero() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");

        press(OWNER, CallbackData.edit(1, 1));
        press(OWNER, CallbackData.firstWon(1, 1));
        assertThat(dataOf(gateway.lastScreen())).contains("score:1:1:16:0");

        assertThat(press(OWNER, "score:1:1:16:0")).isNull();

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(16, 0));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void scoreCanBeCorrectedBeforeNextRound() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));

        press(OWNER, CallbackData.edit(1, 1));
        assertThat(press(OWNER, CallbackData.score(1, 1, 7, 14))).isNull();

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(7, 14));

        press(OWNER, CallbackData.next(1));
        assertThat(tournament().rounds()).hasSize(2);
    }

    @Test
    void raceToScoreCanBeCorrectedBySamePath() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        press(OWNER, CallbackData.score(1, 1, 16, 5));
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(16, 5));

        press(OWNER, CallbackData.edit(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreFirst(TEXTS, tournament(), 1, 1));
        press(OWNER, CallbackData.firstWon(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreSecond(TEXTS, tournament(), 1, 1));
        assertThat(press(OWNER, "score:1:1:16:9")).isNull();

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(16, 9));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void repeatedNextPressWithOldRoundNumberAddsNoRound() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.next(1));
        assertThat(tournament().rounds()).hasSize(2);
        int savesBefore = repository.saves();
        ChatSession before = session();

        String answer = press(OWNER, CallbackData.next(1));

        assertThat(answer).isEqualTo(STALE);
        assertThat(tournament().rounds()).hasSize(2);
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void scoreButtonsOfPastRoundAreStaleAndChangeNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.next(1));
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, CallbackData.score(1, 1, 16, 7))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.firstWon(1, 1))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.edit(1, 1))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void buttonsOfUnknownCourtAreStale() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        ChatSession before = session();

        assertThat(press(OWNER, "edit:1:9")).isEqualTo(STALE);
        assertThat(press(OWNER, "first_won:1:9")).isEqualTo(STALE);
        assertThat(press(OWNER, "score:1:9:14:7")).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.firstWon(1, 1))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
    }

    @Test
    void finishAsksForConfirmationAndCancelReturnsToRound() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, CallbackData.finish())).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.confirmFinish(TEXTS, tournament()));
        assertThat(gateway.lastScreen().text())
                .isEqualTo("Завершить турнир? Раунд 1 без счёта не будет учтён.");
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);

        assertThat(press(OWNER, CallbackData.finishNo())).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void finalShowsResultsAndDropsUnfinishedRound() {
        toPlaying(Mode.AMERICANO, ScoringType.RACE_TO, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        scoreAllCourts(21, 0);
        press(OWNER, CallbackData.next(1));
        press(OWNER, CallbackData.score(2, 1, 21, 5));
        assertThat(currentRound().isComplete()).isFalse();

        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
        Tournament finished = tournament();
        assertThat(finished.finished()).isTrue();
        assertThat(finished.rounds()).hasSize(1);
        assertThat(finished.rounds().get(0).number()).isEqualTo(1);
        assertThat(finished.rounds().get(0).isComplete()).isTrue();
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.results(TEXTS, finished));
        assertThat(gateway.lastScreen().text()).startsWith("🏆 Турнир завершён");

        List<Standing> standings = Standings.of(finished);
        assertThat(standings).extracting(Standing::points)
                .containsExactlyInAnyOrder(21, 21, 21, 21, 0, 0, 0, 0);
        assertThat(standings).allSatisfy(standing -> assertThat(standing.played()).isEqualTo(1));
    }

    @Test
    void finishKeepsScoredMatchOfLastMexicanoRound() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        scoreAllCourts(14, 7);
        press(OWNER, CallbackData.next(1));
        press(OWNER, CallbackData.score(2, 2, 11, 10));

        press(OWNER, CallbackData.finish());
        assertThat(gateway.lastScreen().text()).isEqualTo(
                "Завершить турнир? Введённые счета раунда 2 будут учтены."
                        + "\n\nБез счёта, не учитываются: корт 1");
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        Tournament finished = tournament();
        assertThat(finished.rounds()).hasSize(2);
        Round last = finished.rounds().get(1);
        assertThat(last.number()).isEqualTo(2);
        assertThat(last.matches()).hasSize(1);
        assertThat(last.matches().get(0).court()).isEqualTo(2);
        assertThat(last.matches().get(0).score()).isEqualTo(new Score(11, 10));
        assertThat(last.isComplete()).isTrue();

        List<Standing> standings = Standings.of(finished);
        Match kept = last.matches().get(0);
        List<String> court2 = List.of(
                kept.first().a().name(), kept.first().b().name(),
                kept.second().a().name(), kept.second().b().name());
        for (Standing standing : standings) {
            int expectedMatches = court2.contains(standing.player().name()) ? 2 : 1;
            assertThat(standing.played()).as("played %s", standing.player().name())
                    .isEqualTo(expectedMatches);
        }
        assertThat(standings.stream().mapToInt(Standing::points).sum()).isEqualTo(126);
    }

    @Test
    void finishWithPartlyEnteredOnlyRoundSendsImageAndRanksPlayersWhoPlayed() {
        gateway.photoSucceeds();
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 2, 14, 7));

        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));

        List<Standing> standings = Standings.of(tournament());
        assertThat(standings).extracting(Standing::played).containsExactly(1, 1, 1, 1, 0, 0, 0, 0);
        assertThat(standings).extracting(Standing::points)
                .containsExactly(14, 14, 7, 7, 0, 0, 0, 0);
    }

    @Test
    void finishConfirmationChangesNothingAndCancelKeepsEnteredScores() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 2, 14, 7));
        Tournament before = tournament();
        ChatSession sessionBefore = session();
        int savesBefore = repository.saves();

        press(OWNER, CallbackData.table());
        assertThat(gateway.lastScreen().text()).isEqualTo(
                "📊 Таблица\n\n"
                        + "1. Иван · — (ещё не играл)\n"
                        + "2. Пётр · — (ещё не играл)\n"
                        + "3. Саша · — (ещё не играл)\n"
                        + "4. Миша · — (ещё не играл)\n"
                        + "5. Олег · — (ещё не играл)\n"
                        + "6. Андрей · — (ещё не играл)\n"
                        + "7. Сергей · — (ещё не играл)\n"
                        + "8. Артём · — (ещё не играл)\n"
                        + "\nВ скобках — очки за сколько матчей и разница мячей");
        press(OWNER, CallbackData.back());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));

        press(OWNER, CallbackData.finish());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.confirmFinish(TEXTS, before));
        assertThat(gateway.lastScreen().text()).isEqualTo(
                "Завершить турнир? Введённые счета раунда 1 будут учтены."
                        + "\n\nБез счёта, не учитываются: корт 1");
        assertThat(session()).isEqualTo(sessionBefore);
        assertThat(repository.saves()).isEqualTo(savesBefore);

        assertThat(press(OWNER, CallbackData.finishNo())).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));
        assertThat(session()).isEqualTo(sessionBefore);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(scoreOf(1, 2)).isEqualTo(new Score(14, 7));
        assertThat(currentRound().isComplete()).isFalse();
    }

    @Test
    void tournamentExceptionIsShownAsTextAndBotKeepsWorking() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, "score:1:1:5:5")).isEqualTo("Неверный счёт матча: 5:5");
        assertThat(press(OWNER, CallbackData.next(1)))
                .isEqualTo("Сначала введите счёт всех матчей раунда 1");
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);

        assertThat(press(OWNER, CallbackData.table())).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.table(TEXTS, tournament()));
        assertThat(press(OWNER, CallbackData.score(1, 1, 14, 7))).isNull();
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));
    }

    @Test
    void foreignPressesAreRejectedAndChangeNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        ChatSession before = session();
        int sentBefore = gateway.sent().size();
        int editedBefore = gateway.edited().size();

        assertThat(press(OTHER, CallbackData.table())).isEqualTo(NOT_OWNER);
        assertThat(press(OTHER, "score:1:1:16:7")).isEqualTo(NOT_OWNER);
        assertThat(press(OTHER, CallbackData.next(1))).isEqualTo(NOT_OWNER);
        assertThat(press(OTHER, CallbackData.finishYes())).isEqualTo(NOT_OWNER);

        assertThat(session()).isEqualTo(before);
        assertThat(gateway.sent()).hasSize(sentBefore);
        assertThat(gateway.edited()).hasSize(editedBefore);

        text(OTHER, "текст во время турнира");
        assertThat(session()).isEqualTo(before);
    }

    @Test
    void everyPlayPressGetsExactlyOneAnswer() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        int answersBefore = gateway.answers().size();

        assertThat(press(OWNER, CallbackData.table())).isNull();
        assertThat(press(OTHER, CallbackData.back())).isEqualTo(NOT_OWNER);
        assertThat(press(OWNER, "button:garbage")).isEqualTo(STALE);
        assertThat(press(OWNER, "score:1:1:1:1")).isEqualTo("Неверный счёт матча: 1:1");

        List<String> answers = gateway.answers();
        assertThat(answers).hasSize(answersBefore + 4);
        assertThat(answers.get(answersBefore)).isNull();
        assertThat(answers.get(answersBefore + 1)).isEqualTo(NOT_OWNER);
        assertThat(answers.get(answersBefore + 2)).isEqualTo(STALE);
        assertThat(answers.get(answersBefore + 3)).isEqualTo("Неверный счёт матча: 1:1");
    }

    @Test
    void backFromTableAndTotalScoreScreenReturnsToRound() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        Tournament before = tournament();
        int savesBefore = repository.saves();

        press(OWNER, CallbackData.table());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.table(TEXTS, before));
        press(OWNER, CallbackData.back());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));

        press(OWNER, CallbackData.edit(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreTotal(TEXTS, before, 1, 1));
        press(OWNER, CallbackData.back());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));

        press(OWNER, CallbackData.edit(1, 2));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreTotal(TEXTS, before, 1, 2));
        press(OWNER, CallbackData.back());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));

        assertThat(tournament()).isEqualTo(before);
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));
        assertThat(scoreOf(1, 2)).isNull();
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void backFromFirstAndSecondScoreScreensReturnsToRound() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        Tournament before = tournament();
        int savesBefore = repository.saves();

        press(OWNER, CallbackData.edit(1, 1));
        press(OWNER, CallbackData.back());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));

        press(OWNER, CallbackData.edit(1, 1));
        press(OWNER, CallbackData.firstWon(1, 1));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.scoreSecond(TEXTS, before, 1, 1));
        press(OWNER, CallbackData.back());
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before));

        assertThat(tournament()).isEqualTo(before);
        assertThat(scoreOf(1, 1)).isNull();
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void resultsButtonAfterLastAmericanoRoundSendsPhotoAndShortMessage() {
        gateway.photoSucceeds();
        toPlaying(Mode.AMERICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.next(1));
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.next(2));
        scoreAllCourts(16, 0);

        assertThat(texts(gateway.lastScreen())).contains("🏆 Итоги").doesNotContain("➡️ Следующий раунд");
        assertThat(dataOf(gateway.lastScreen())).contains("results:3");

        assertThat(press(OWNER, CallbackData.next(3))).isEqualTo("Это был последний раунд турнира");
        assertThat(press(OWNER, CallbackData.results(3))).isNull();

        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
        Tournament finished = tournament();
        assertThat(finished.finished()).isTrue();
        assertThat(finished.rounds()).hasSize(3);
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));
    }

    @Test
    void lastAmericanoRoundHidesFinishButStillAllowsScoreEdit() {
        gateway.photoSucceeds();
        toPlaying(Mode.AMERICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.next(1));
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.next(2));
        scoreAllCourts(16, 0);

        assertThat(texts(gateway.lastScreen())).containsExactly(
                "✏️ Корт 1", "📊 Таблица", "📜 Сыгранные", "🏆 Итоги");

        assertThat(press(OWNER, CallbackData.edit(3, 1))).isNull();
        assertThat(press(OWNER, CallbackData.score(3, 1, 16, 5))).isNull();
        assertThat(scoreOf(3, 1)).isEqualTo(new Score(16, 5));
        assertThat(texts(gateway.lastScreen()))
                .containsExactly("✏️ Корт 1", "📊 Таблица", "📜 Сыгранные", "🏆 Итоги");

        assertThat(press(OWNER, CallbackData.results(3))).isNull();
        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
        assertThat(gateway.photos()).hasSize(1);
    }

    @Test
    void photoSuccessShowsCaptionAndShortMessageOnOldMessage() {
        gateway.photoSucceeds();
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);

        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        assertThat(gateway.photos()).hasSize(1);
        FakeGateway.Photo photo = gateway.photos().get(0);
        assertThat(photo.chatId()).isEqualTo(CHAT);
        assertThat(photo.png()).isNotEmpty();
        String winner = Standings.of(tournament()).get(0).player().name();
        assertThat(photo.caption().text()).isEqualTo("🏆 Турнир завершён! Победитель — " + winner);
        assertThat(texts(photo.caption())).containsExactly("🎾 Новый турнир");
        assertThat(dataOf(photo.caption())).containsExactly(CallbackData.newTournament());
        assertThat(photo.caption().styles()).hasSize(1);
        assertThat(photo.caption().styles().get(0).kind()).isEqualTo(TextStyle.Kind.BOLD);
        assertThat(photo.caption().text()
                .substring(photo.caption().styles().get(0).offset(),
                        photo.caption().styles().get(0).offset() + photo.caption().styles().get(0).length()))
                .isEqualTo(winner);

        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));
        assertThat(gateway.lastScreen().text()).isEqualTo("🏁 Турнир завершён");
        assertThat(gateway.lastScreen().rows()).isEmpty();
        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
    }

    @Test
    void finishOrderIsSaveAnswerDrawPhotoAndEdit() {
        gateway.photoSucceeds();
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.finish());

        List<String> timeline = new ArrayList<>();
        PlayHandler handler = new PlayHandler(
                recordingRepository(timeline),
                new TimelineGateway(gateway, timeline),
                new TournamentService(new Random(2026)),
                (tournament, texts) -> {
                    timeline.add("image");
                    return new byte[] {1};
                });
        int answersBefore = gateway.answered().size();

        handler.onCallback(session(), OWNER, finishYes(), MESSAGE, "cb-order");

        assertThat(gateway.answered()).hasSize(answersBefore + 1);
        assertThat(gateway.answered().get(answersBefore).callbackId()).isEqualTo("cb-order");
        assertThat(timeline).containsExactly(
                "save", "answered", "sent", "image", "photo", "edited");
    }

    @Test
    void imageFailureFallsBackToTextResults() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.finish());
        PlayHandler handler = new PlayHandler(repository, gateway, new TournamentService(new Random(2026)),
                (tournament, texts) -> {
                    throw new IllegalStateException("font unavailable");
                });
        int answersBefore = gateway.answered().size();

        handler.onCallback(session(), OWNER, finishYes(), MESSAGE, "cb-image");

        assertThat(gateway.answered()).hasSize(answersBefore + 1);
        assertThat(gateway.photos()).isEmpty();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.results(TEXTS, tournament()));
        assertThat(texts(gateway.lastScreen())).containsExactly("🎾 Новый турнир");
        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
    }

    @Test
    void withoutFinishedRoundsImageIsNotDrawn() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        press(OWNER, CallbackData.finish());
        boolean[] drawn = {false};
        PlayHandler handler = new PlayHandler(repository, gateway, new TournamentService(new Random(2026)),
                (tournament, texts) -> {
                    drawn[0] = true;
                    return new byte[] {1};
                });
        int answersBefore = gateway.answered().size();

        handler.onCallback(session(), OWNER, finishYes(), MESSAGE, "cb-noround");

        assertThat(gateway.answered()).hasSize(answersBefore + 1);
        assertThat(drawn[0]).isFalse();
        assertThat(gateway.photos()).isEmpty();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.results(TEXTS, tournament()));
        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
    }

    private static CallbackData finishYes() {
        return CallbackData.parse(CallbackData.finishYes()).orElseThrow();
    }

    private SessionRepository recordingRepository(List<String> timeline) {
        return new SessionRepository() {
            @Override
            public Optional<ChatSession> find(long chatId) {
                return repository.find(chatId);
            }

            @Override
            public void save(ChatSession session) {
                timeline.add("save");
                repository.save(session);
            }

            @Override
            public void delete(long chatId) {
                repository.delete(chatId);
            }
        };
    }

    private static final class TimelineGateway implements BotGateway {
        private final BotGateway delegate;
        private final List<String> timeline;

        private TimelineGateway(BotGateway delegate, List<String> timeline) {
            this.delegate = delegate;
            this.timeline = timeline;
        }

        @Override
        public void send(long chatId, Screen screen) {
            timeline.add("sent");
            delegate.send(chatId, screen);
        }

        @Override
        public void edit(long chatId, int messageId, Screen screen) {
            timeline.add("edited");
            delegate.edit(chatId, messageId, screen);
        }

        @Override
        public void answer(String callbackId, String text) {
            timeline.add("answered");
            delegate.answer(callbackId, text);
        }

        @Override
        public boolean sendPhoto(long chatId, byte[] png, Screen caption) {
            timeline.add("photo");
            return delegate.sendPhoto(chatId, png, caption);
        }
    }

    @Test
    void newTournamentAfterFinalStartsNewSetup() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.finish());
        press(OWNER, CallbackData.finishYes());
        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
        int sentBefore = gateway.sent().size();
        int editedBefore = gateway.edited().size();

        assertThat(press(OTHER, CallbackData.newTournament())).isNull();

        assertThat(gateway.edited()).hasSize(editedBefore);
        assertThat(gateway.sent()).hasSize(sentBefore + 1);
        assertThat(gateway.sent().get(sentBefore).screen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(TEXTS));
        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().ownerId()).isEqualTo(OTHER);
        assertThat(session().tournament()).isNull();
        assertThat(session().names()).isEmpty();
    }

    @Test
    void staleButtonsAfterFinalChangeNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.finish());
        press(OWNER, CallbackData.finishYes());
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, CallbackData.table())).isEqualTo(STALE);
        assertThat(press(OWNER, "edit:1:1")).isEqualTo(STALE);
        assertThat(press(OWNER, "score:1:1:16:7")).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.next(1))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.finish())).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.finishYes())).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    private List<Screen> historyMessages() {
        return gateway.sent().stream()
                .map(FakeGateway.Sent::screen)
                .filter(screen -> screen.text().startsWith("📜 Сыгранные"))
                .toList();
    }

    @Test
    void historyButtonShowsListAndKeepsSession() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        assertThat(texts(gateway.lastScreen())).doesNotContain("📜 Сыгранные");
        int sentBefore = gateway.sent().size();

        scoreAllCourts(14, 7);
        assertThat(texts(gateway.lastScreen())).contains("📜 Сыгранные");
        ChatSession before = session();
        int savesBefore = repository.saves();
        int editedBefore = gateway.edited().size();

        assertThat(press(OWNER, CallbackData.history(1))).isNull();

        Screen shown = gateway.lastScreen();
        assertThat(shown.text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("14:7")
                .contains("Чтобы исправить счёт, нажмите номер раунда.")
                .doesNotContain(" из ");
        assertThat(shown.rows()).hasSize(2);
        assertThat(texts(shown)).containsExactly("✏️ 1", "↩️ К раунду");
        assertThat(dataOf(shown)).containsExactly(CallbackData.correct(1), CallbackData.back());
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(gateway.edited()).hasSize(editedBefore + 1);
        assertThat(gateway.sent()).hasSize(sentBefore);
    }

    @Test
    void historyButtonOpensLastPage() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        for (int round = 1; round <= 9; round++) {
            scoreAllCourts(14, 7);
            if (round < 9) {
                press(OWNER, CallbackData.next(round));
            }
        }
        String data = dataOf(gateway.lastScreen()).stream()
                .filter(button -> button.startsWith("history:"))
                .findFirst()
                .orElseThrow();
        assertThat(data).isEqualTo(CallbackData.history(2));

        assertThat(press(OWNER, data)).isNull();

        assertThat(gateway.lastScreen().text())
                .startsWith("📜 Сыгранные раунды (2 из 2)")
                .contains("Раунд 9")
                .doesNotContain("Раунд 1\n");
        assertThat(texts(gateway.lastScreen())).containsExactly("⬅️ Раньше", "✏️ 9", "↩️ К раунду");
        assertThat(dataOf(gateway.lastScreen()))
                .containsExactly(CallbackData.history(1), CallbackData.correct(9), CallbackData.back());
    }

    @Test
    void historyPageOutOfRangeIsStaleAndChangesNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(14, 7);
        ChatSession before = session();
        int savesBefore = repository.saves();
        int editedBefore = gateway.edited().size();

        assertThat(press(OWNER, CallbackData.history(2))).isEqualTo(STALE);
        assertThat(press(OWNER, "history:0")).isEqualTo(STALE);
        assertThat(press(OWNER, "history:abc")).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(gateway.edited()).hasSize(editedBefore);
    }

    @Test
    void historyAfterFinishIsStale() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(14, 7);
        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, CallbackData.history(1))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void earlyFinishMexicanoMessageKeepsOnlyScoredMatches() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 2, 11, 10));
        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        List<Screen> history = historyMessages();
        assertThat(history).hasSize(1);
        assertThat(history.get(0).text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("Корт 2: ")
                .contains("11:10")
                .doesNotContain("Корт 1: ")
                .doesNotContain("Раунд 2");
        assertThat(history.get(0).rows()).isEmpty();
        assertThat(history.get(0).forceReply()).isFalse();
    }

    @Test
    void earlyFinishAmericanoMessageDropsPartialRound() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        scoreAllCourts(14, 7);
        press(OWNER, CallbackData.next(1));
        press(OWNER, CallbackData.score(2, 1, 11, 10));
        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        List<Screen> history = historyMessages();
        assertThat(history).hasSize(1);
        assertThat(history.get(0).text())
                .contains("Раунд 1")
                .contains("Корт 1: ")
                .doesNotContain("Раунд 2");
        assertThat(history.get(0).rows()).isEmpty();
    }

    @Test
    void finishWithoutFinishedRoundsSendsNoHistoryMessage() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        int sentBefore = gateway.sent().size();
        press(OWNER, CallbackData.finish());

        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        assertThat(gateway.sent()).hasSize(sentBefore);
        assertThat(historyMessages()).isEmpty();
        assertThat(gateway.photos()).isEmpty();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.results(TEXTS, tournament()));
    }

    @Test
    void finishYesSendsOneMessagePerPageBeforePhoto() {
        gateway.photoSucceeds();
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        for (int round = 1; round <= 9; round++) {
            scoreAllCourts(14, 7);
            if (round < 9) {
                press(OWNER, CallbackData.next(round));
            }
        }
        press(OWNER, CallbackData.finish());
        List<String> timeline = new ArrayList<>();
        PlayHandler handler = new PlayHandler(
                recordingRepository(timeline),
                new TimelineGateway(gateway, timeline),
                new TournamentService(new Random(2026)),
                (tournament, texts) -> {
                    timeline.add("image");
                    return new byte[] {1};
                });

        handler.onCallback(session(), OWNER, finishYes(), MESSAGE, "cb-pages");

        assertThat(timeline).containsExactly(
                "save", "answered", "sent", "sent", "image", "photo", "edited");
        List<Screen> history = historyMessages();
        assertThat(history).hasSize(2);
        assertThat(history.get(0).rows()).isEmpty();
        assertThat(history.get(0).text()).startsWith("📜 Сыгранные раунды (1 из 2)");
        assertThat(history.get(1).text())
                .startsWith("📜 Сыгранные раунды (2 из 2)")
                .contains("Раунд 9");
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));
    }

    @Test
    void resultsPathSendsHistoryMessageBeforePhoto() {
        gateway.photoSucceeds();
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(14, 7);
        press(OWNER, CallbackData.next(1));
        scoreAllCourts(14, 7);
        press(OWNER, CallbackData.next(2));
        scoreAllCourts(14, 7);
        assertThat(texts(gateway.lastScreen())).contains("🏆 Итоги");
        List<String> timeline = new ArrayList<>();
        PlayHandler handler = new PlayHandler(
                recordingRepository(timeline),
                new TimelineGateway(gateway, timeline),
                new TournamentService(new Random(2026)),
                (tournament, texts) -> {
                    timeline.add("image");
                    return new byte[] {1};
                });

        handler.onCallback(session(), OWNER,
                CallbackData.parse(CallbackData.results(3)).orElseThrow(), MESSAGE, "cb-results");

        assertThat(timeline).containsExactly("save", "answered", "sent", "image", "photo", "edited");
        List<Screen> history = historyMessages();
        assertThat(history).hasSize(1);
        assertThat(history.get(0).text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("Раунд 2", "Раунд 3")
                .doesNotContain(" из ");
        assertThat(history.get(0).rows()).isEmpty();
        assertThat(gateway.photos()).hasSize(1);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.finished(TEXTS));
    }

    @Test
    void historySendFailureStillShowsResults() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        scoreAllCourts(14, 7);
        press(OWNER, CallbackData.finish());
        int answersBefore = gateway.answered().size();
        BotGateway failing = new BotGateway() {
            @Override
            public void send(long chatId, Screen screen) {
                throw new IllegalStateException("no connection");
            }

            @Override
            public void edit(long chatId, int messageId, Screen screen) {
                gateway.edit(chatId, messageId, screen);
            }

            @Override
            public void answer(String callbackId, String text) {
                gateway.answer(callbackId, text);
            }

            @Override
            public boolean sendPhoto(long chatId, byte[] png, Screen caption) {
                return gateway.sendPhoto(chatId, png, caption);
            }
        };
        PlayHandler handler = new PlayHandler(repository, failing, new TournamentService(new Random(2026)));

        handler.onCallback(session(), OWNER, finishYes(), MESSAGE, "cb-histfail");

        assertThat(gateway.answered()).hasSize(answersBefore + 1);
        assertThat(gateway.answered().get(answersBefore).callbackId()).isEqualTo("cb-histfail");
        assertThat(gateway.lastScreen()).isEqualTo(Screens.results(TEXTS, tournament()));
        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
    }

    @Test
    void correctWithOneCourtOpensScoreEntryAndBackGoesToList() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        press(OWNER, CallbackData.next(1));

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();

        assertThat(gateway.lastScreen()).isEqualTo(Screens.correctTotal(TEXTS, tournament(), 1, 1));
        String back = dataOf(gateway.lastScreen()).get(dataOf(gateway.lastScreen()).size() - 1);
        assertThat(back).isEqualTo(CallbackData.history(1));

        assertThat(press(OWNER, back)).isNull();
        assertThat(gateway.lastScreen().text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("Чтобы исправить счёт, нажмите номер раунда.");
        assertThat(dataOf(gateway.lastScreen())).contains(CallbackData.correct(1));
        assertThat(press(OWNER, CallbackData.correct(1))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.correctTotal(TEXTS, tournament(), 1, 1));
    }

    @Test
    void fourCourtsWithFivePlayersCorrectOpensScoreEntryDirectly() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 4,
                "Иван", "Пётр", "Саша", "Миша", "Олег");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        press(OWNER, CallbackData.next(1));

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.correctTotal(TEXTS, tournament(), 1, 1));

        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 21, 0)))
                .isEqualTo("Счёт исправлен");
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(21, 0));
    }

    @Test
    void correctsTotalScoreOfPastRoundThroughRoundScreen() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        press(OWNER, CallbackData.score(1, 2, 11, 10));
        press(OWNER, CallbackData.next(1));
        ChatSession before = session();

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();

        Screen roundScreen = gateway.lastScreen();
        assertThat(roundScreen).isEqualTo(Screens.correctRound(TEXTS, tournament(), 1));
        assertThat(roundScreen.text())
                .startsWith("Раунд 1\nКорт 1: ")
                .contains(", 14:7")
                .contains("\nКорт 2: ")
                .contains(", 11:10")
                .endsWith("\n\nВыберите корт.");
        assertThat(texts(roundScreen)).containsExactly("✏️ Корт 1", "✏️ Корт 2", "↩️ К списку");
        assertThat(dataOf(roundScreen)).containsExactly(
                CallbackData.correctCourt(1, 1), CallbackData.correctCourt(1, 2),
                CallbackData.history(1));

        assertThat(press(OWNER, CallbackData.correctCourt(1, 1))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.correctTotal(TEXTS, tournament(), 1, 1));

        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 21, 0)))
                .isEqualTo("Счёт исправлен");

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(21, 0));
        assertThat(scoreOf(1, 2)).isEqualTo(new Score(11, 10));
        assertThat(session().tournament()).isNotEqualTo(before.tournament());
        assertThat(gateway.lastScreen().text())
                .startsWith("📜 Сыгранные раунды\n\nРаунд 1\n")
                .contains("21:0")
                .contains("11:10");
        assertThat(currentRound().number()).isEqualTo(2);
        assertThat(currentRound().isComplete()).isFalse();
    }

    @Test
    void correctsRaceToScoreInTwoPresses() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 1, 16, 5));
        press(OWNER, CallbackData.score(1, 2, 16, 7));
        press(OWNER, CallbackData.next(1));

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();
        assertThat(press(OWNER, CallbackData.correctCourt(1, 1))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.correctFirst(TEXTS, tournament(), 1, 1));

        assertThat(press(OWNER, CallbackData.correctFirstWon(1, 1))).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.correctSecond(TEXTS, tournament(), 1, 1));
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(16, 5));

        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 16, 9)))
                .isEqualTo("Счёт исправлен");

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(16, 9));
        assertThat(scoreOf(1, 2)).isEqualTo(new Score(16, 7));
        assertThat(gateway.lastScreen().text()).contains("16:9").contains("16:7");
    }

    @Test
    void tableAfterCorrectionCountsNewScore() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        assertThat(press(OWNER, CallbackData.table())).isNull();
        assertThat(gateway.lastScreen().text())
                .contains("· 14 (+7)")
                .contains("· 7 (−7)");

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();
        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 21, 0)))
                .isEqualTo("Счёт исправлен");

        assertThat(press(OWNER, CallbackData.table())).isNull();
        assertThat(gateway.lastScreen().text())
                .contains("· 21 (+21)")
                .contains("· 0 (−21)")
                .doesNotContain("(+7)")
                .doesNotContain("(−7)");
    }

    @Test
    void correctScoreShowsPageWithRoundAndSavesSession() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        for (int round = 1; round <= 9; round++) {
            scoreAllCourts(14, 7);
            if (round < 9) {
                press(OWNER, CallbackData.next(round));
            }
        }
        assertThat(press(OWNER, CallbackData.history(1))).isNull();
        assertThat(gateway.lastScreen().text()).startsWith("📜 Сыгранные раунды (1 из 2)");
        int savesBefore = repository.saves();
        ChatSession before = session();

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();
        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 21, 0)))
                .isEqualTo("Счёт исправлен");

        assertThat(scoreOf(1, 1)).isEqualTo(new Score(21, 0));
        assertThat(repository.saves()).isEqualTo(savesBefore + 1);
        assertThat(session()).isNotEqualTo(before);
        assertThat(session().tournament().rounds().get(0).matches().get(0).score())
                .isEqualTo(new Score(21, 0));
        Screen shown = gateway.lastScreen();
        assertThat(shown.text())
                .startsWith("📜 Сыгранные раунды (1 из 2)")
                .contains("Раунд 1")
                .contains("21:0")
                .contains("Раунд 8")
                .doesNotContain("Раунд 9");
        assertThat(dataOf(shown)).contains(CallbackData.correct(1));
    }

    @Test
    void staleCorrectionButtonsChangeNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        ChatSession half = session();
        int savesHalf = repository.saves();

        assertThat(press(OWNER, CallbackData.correct(1))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correct(2))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctCourt(1, 2))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 21, 0))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctScore(2, 1, 21, 0))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctFirstWon(1, 1))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(half);
        assertThat(repository.saves()).isEqualTo(savesHalf);

        press(OWNER, CallbackData.score(1, 2, 11, 10));
        ChatSession complete = session();
        int savesComplete = repository.saves();
        assertThat(press(OWNER, CallbackData.correctCourt(1, 9))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctScore(1, 9, 21, 0))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctFirstWon(1, 9))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctFirstWon(1, 1))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(complete);
        assertThat(repository.saves()).isEqualTo(savesComplete);

        press(OWNER, CallbackData.finish());
        assertThat(press(OWNER, CallbackData.finishYes())).isNull();
        ChatSession finished = session();
        int savesFinished = repository.saves();
        assertThat(press(OWNER, CallbackData.correct(1))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctCourt(1, 1))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctScore(1, 1, 21, 0))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.correctFirstWon(1, 1))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(finished);
        assertThat(repository.saves()).isEqualTo(savesFinished);
    }

    @Test
    void foreignCorrectionPressesAreRejectedAndChangeNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        press(OWNER, CallbackData.score(1, 2, 11, 10));
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OTHER, CallbackData.correct(1))).isEqualTo(NOT_OWNER);
        assertThat(press(OTHER, CallbackData.correctCourt(1, 1))).isEqualTo(NOT_OWNER);
        assertThat(press(OTHER, CallbackData.correctScore(1, 1, 21, 0))).isEqualTo(NOT_OWNER);
        assertThat(press(OTHER, CallbackData.correctFirstWon(1, 1))).isEqualTo(NOT_OWNER);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));
    }

    @Test
    void mexicanoCorrectionMentionsFixedPairsUntilLastStartedRound() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        press(OWNER, CallbackData.score(1, 2, 11, 10));
        press(OWNER, CallbackData.next(1));
        press(OWNER, CallbackData.score(2, 1, 11, 10));
        press(OWNER, CallbackData.score(2, 2, 14, 7));

        assertThat(press(OWNER, CallbackData.correct(1))).isNull();
        assertThat(gateway.lastScreen().text())
                .contains("Пары следующих раундов уже составлены и не изменятся.");

        assertThat(press(OWNER, CallbackData.correct(2))).isNull();
        assertThat(gateway.lastScreen().text())
                .startsWith("Раунд 2")
                .doesNotContain("Пары следующих");
    }

    @Test
    void futureButtonShowsListAndKeepsSession() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша", "Олег");
        assertThat(texts(gateway.lastScreen())).contains("📅 Будущие");
        ChatSession before = session();
        int savesBefore = repository.saves();
        int editedBefore = gateway.edited().size();

        assertThat(press(OWNER, CallbackData.future(1))).isNull();

        Screen shown = gateway.lastScreen();
        assertThat(shown.text())
                .startsWith("📅 Будущие раунды\n\nРаунд 2")
                .contains("Отдыхают: ")
                .contains("Чтобы сыграть раунд вместо текущего");
        assertThat(shown.rows().get(shown.rows().size() - 1)).extracting(Button::text)
                .containsExactly("↩️ К раунду");
        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(gateway.edited()).hasSize(editedBefore + 1);

        assertThat(press(OWNER, CallbackData.back())).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, before.tournament()));
    }

    @Test
    void futurePageOutOfRangeIsStaleAndChangesNothing() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша", "Олег");
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, CallbackData.future(2))).isEqualTo(STALE);
        assertThat(press(OWNER, "future:0")).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void pickStartsChosenRoundImmediatelyAfterCompleteCurrent() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша", "Олег");
        scoreAllCourts(14, 7);
        List<Round> before = tournament().schedule();
        Round former3 = before.get(2);
        String pickData = CallbackData.pick(1, 3, RoundLists.control(former3));

        assertThat(press(OWNER, CallbackData.future(1))).isNull();
        assertThat(press(OWNER, pickData)).isNull();

        assertThat(tournament().rounds()).hasSize(2);
        assertThat(currentRound().number()).isEqualTo(2);
        assertThat(currentRound().matches()).isEqualTo(former3.matches());
        assertThat(currentRound().resting()).isEqualTo(former3.resting());
        assertThat(tournament().schedule()).extracting(Round::number).containsExactly(1, 2, 3, 4, 5);
        assertThat(tournament().schedule().get(1).matches()).isEqualTo(former3.matches());
        assertThat(tournament().schedule().get(2).matches()).isEqualTo(before.get(1).matches());
        assertThat(tournament().schedule().get(3).matches()).isEqualTo(before.get(3).matches());
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void pickReplacesCurrentWithoutScore() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша", "Олег");
        List<Round> before = tournament().schedule();
        Round former3 = before.get(2);
        String pickData = CallbackData.pick(1, 3, RoundLists.control(former3));

        assertThat(press(OWNER, CallbackData.future(1))).isNull();
        assertThat(press(OWNER, pickData)).isNull();

        assertThat(tournament().rounds()).hasSize(1);
        assertThat(currentRound().number()).isEqualTo(1);
        assertThat(currentRound().matches()).isEqualTo(former3.matches());
        assertThat(tournament().schedule().get(0).matches()).isEqualTo(former3.matches());
        assertThat(tournament().schedule().get(1).matches()).isEqualTo(before.get(0).matches());
        assertThat(tournament().schedule()).extracting(Round::number).containsExactly(1, 2, 3, 4, 5);
        assertThat(scoreOf(1, 1)).isNull();
        assertThat(gateway.lastScreen()).isEqualTo(Screens.round(TEXTS, tournament()));
    }

    @Test
    void repeatedPickPressAfterStartingRoundIsStaleAndChangesNothing() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша", "Олег");
        scoreAllCourts(14, 7);
        String pickData = CallbackData.pick(1, 3, RoundLists.control(tournament().schedule().get(2)));
        press(OWNER, CallbackData.future(1));
        press(OWNER, pickData);
        ChatSession afterPick = session();
        int savesAfterPick = repository.saves();

        assertThat(press(OWNER, pickData)).isEqualTo(STALE);

        assertThat(session()).isEqualTo(afterPick);
        assertThat(repository.saves()).isEqualTo(savesAfterPick);
        assertThat(tournament().rounds()).hasSize(2);
        assertThat(currentRound().number()).isEqualTo(2);
    }

    @Test
    void repeatedPickPressAfterReplacingRoundIsStaleAndChangesNothing() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша", "Олег");
        String pickData = CallbackData.pick(1, 3, RoundLists.control(tournament().schedule().get(2)));
        press(OWNER, CallbackData.future(1));
        press(OWNER, pickData);
        ChatSession afterPick = session();
        int savesAfterPick = repository.saves();

        assertThat(press(OWNER, pickData)).isEqualTo(STALE);

        assertThat(session()).isEqualTo(afterPick);
        assertThat(repository.saves()).isEqualTo(savesAfterPick);
        assertThat(tournament().rounds()).hasSize(1);
        assertThat(currentRound().number()).isEqualTo(1);
        assertThat(currentRound().matches()).isEqualTo(afterPick.tournament().rounds().get(0).matches());
    }

    @Test
    void pickWithoutRestingIsStaleAndChangesNothing() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём");
        assertThat(texts(gateway.lastScreen())).contains("📅 Будущие");
        assertThat(press(OWNER, CallbackData.future(1))).isNull();
        assertThat(texts(gateway.lastScreen()))
                .doesNotContain("▶️ 2")
                .doesNotContain("▶️ 3");
        assertThat(gateway.lastScreen().text()).doesNotContain("нажмите");

        ChatSession before = session();
        int savesBefore = repository.saves();
        String pickData = CallbackData.pick(1, 2, RoundLists.control(tournament().schedule().get(1)));

        assertThat(press(OWNER, pickData)).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(tournament().rounds()).hasSize(1);
    }

    @Test
    void pickWithPartialScoresAnswersWithExceptionAndChangesNothing() {
        toPlaying(Mode.AMERICANO, ScoringType.TOTAL, 21, 2,
                "Иван", "Пётр", "Саша", "Миша", "Олег", "Андрей", "Сергей", "Артём", "Коля");
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        assertThat(currentRound().isComplete()).isFalse();
        ChatSession before = session();
        int savesBefore = repository.saves();
        String pickData = CallbackData.pick(1, 2, RoundLists.control(tournament().schedule().get(1)));

        assertThat(press(OWNER, pickData))
                .isEqualTo("Сначала введите счёт всех матчей раунда 1");

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
        assertThat(tournament().rounds()).hasSize(1);
        assertThat(scoreOf(1, 1)).isEqualTo(new Score(14, 7));
    }

    @Test
    void mexicanoFutureAndPickAreStaleAndChangeNothing() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        ChatSession before = session();
        int savesBefore = repository.saves();

        assertThat(press(OWNER, CallbackData.future(1))).isEqualTo(STALE);
        assertThat(press(OWNER, CallbackData.pick(1, 2, 0))).isEqualTo(STALE);

        assertThat(session()).isEqualTo(before);
        assertThat(repository.saves()).isEqualTo(savesBefore);
    }

    @Test
    void finishKeepsLanguage() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        repository.save(session().withLanguage(Language.EN));
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.finish());

        assertThat(press(OWNER, CallbackData.finishYes())).isNull();

        assertThat(session().phase()).isEqualTo(Phase.FINISHED);
        assertThat(session().language()).isEqualTo(Language.EN);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.results(Texts.of(Language.EN), tournament()));
    }

    @Test
    void newTournamentAfterFinalKeepsLanguage() {
        toPlaying(Mode.MEXICANO, ScoringType.RACE_TO, 16, 1, "Иван", "Пётр", "Саша", "Миша");
        repository.save(session().withLanguage(Language.ES));
        scoreAllCourts(16, 0);
        press(OWNER, CallbackData.finish());
        press(OWNER, CallbackData.finishYes());

        assertThat(press(OTHER, CallbackData.newTournament())).isNull();

        assertThat(session().phase()).isEqualTo(Phase.CHOOSE_MODE);
        assertThat(session().language()).isEqualTo(Language.ES);
        assertThat(gateway.lastScreen()).isEqualTo(Screens.chooseMode(Texts.of(Language.ES)));
    }

    @Test
    void playAnswersUseChatLanguageInEnAndEs() {
        for (Language language : List.of(Language.EN, Language.ES)) {
            Texts texts = Texts.of(language);
            repository.delete(CHAT);
            toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
            repository.save(session().withLanguage(language));

            assertThat(press(OTHER, CallbackData.table()))
                    .as("foreign press on %s", language)
                    .isEqualTo(texts.get("answer.notOwner"));
            assertThat(press(OWNER, "button:garbage"))
                    .as("broken data on %s", language)
                    .isEqualTo(texts.get("answer.stale"));
            assertThat(press(OWNER, CallbackData.future(1)))
                    .as("stale press on %s", language)
                    .isEqualTo(texts.get("answer.stale"));
            assertThat(session().language()).isEqualTo(language);
        }
    }

    @Test
    void forceReplyScreenIsNeverShownThroughEdit() {
        toPlaying(Mode.MEXICANO, ScoringType.TOTAL, 21, 1, "Иван", "Пётр", "Саша", "Миша");
        press(OWNER, CallbackData.edit(1, 1));
        press(OWNER, CallbackData.back());
        press(OWNER, CallbackData.table());
        press(OWNER, CallbackData.back());
        press(OWNER, CallbackData.score(1, 1, 14, 7));
        press(OWNER, CallbackData.edit(1, 1));
        press(OWNER, CallbackData.score(1, 1, 7, 14));
        press(OWNER, CallbackData.finish());
        press(OWNER, CallbackData.finishNo());
        press(OWNER, CallbackData.finish());
        press(OWNER, CallbackData.finishYes());
        press(OWNER, CallbackData.newTournament());

        assertThat(gateway.edited()).isNotEmpty();
        assertThat(gateway.edited()).allSatisfy(edit -> assertThat(edit.screen().forceReply()).isFalse());
    }
}
