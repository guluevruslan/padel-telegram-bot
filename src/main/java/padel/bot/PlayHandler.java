package padel.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import padel.card.ResultsCard;
import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.ScoringType;
import padel.domain.Tournament;
import padel.engine.TournamentService;
import padel.i18n.Texts;
import padel.session.ChatSession;
import padel.session.Phase;
import padel.storage.SessionRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;

public final class PlayHandler {
    private static final Logger log = LoggerFactory.getLogger(PlayHandler.class);

    private final SessionRepository sessions;
    private final BotGateway gateway;
    private final TournamentService tournamentService;
    private final BiFunction<Tournament, Texts, byte[]> resultsImage;

    public PlayHandler(SessionRepository sessions, BotGateway gateway, TournamentService tournamentService) {
        this(sessions, gateway, tournamentService,
                (tournament, texts) -> ResultsCard.png(tournament, LocalDate.now(), texts));
    }

    public PlayHandler(SessionRepository sessions, BotGateway gateway, TournamentService tournamentService,
            BiFunction<Tournament, Texts, byte[]> resultsImage) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        this.tournamentService = Objects.requireNonNull(tournamentService, "tournamentService");
        this.resultsImage = Objects.requireNonNull(resultsImage, "resultsImage");
    }

    public void onCallback(ChatSession session, long userId, CallbackData callback, int messageId, String callbackId) {
        switch (callback.action()) {
            case CallbackData.SCORE -> score(session, callback, messageId, callbackId);
            case CallbackData.FIRST_WON -> firstWon(session, callback, messageId, callbackId);
            case CallbackData.EDIT -> edit(session, callback, messageId, callbackId);
            case CallbackData.CORRECT -> correct(session, callback, messageId, callbackId);
            case CallbackData.CORRECT_COURT -> correctCourt(session, callback, messageId, callbackId);
            case CallbackData.CORRECT_SCORE -> correctScore(session, callback, messageId, callbackId);
            case CallbackData.CORRECT_FIRST_WON -> correctFirstWon(session, callback, messageId, callbackId);
            case CallbackData.NEXT -> next(session, callback, messageId, callbackId);
            case CallbackData.RESULTS -> results(session, callback, messageId, callbackId);
            case CallbackData.TABLE -> table(session, messageId, callbackId);
            case CallbackData.HISTORY -> history(session, callback, messageId, callbackId);
            case CallbackData.FUTURE -> future(session, callback, messageId, callbackId);
            case CallbackData.PICK -> pick(session, callback, messageId, callbackId);
            case CallbackData.BACK -> back(session, messageId, callbackId);
            case CallbackData.FINISH -> finish(session, messageId, callbackId);
            case CallbackData.FINISH_YES -> finishYes(session, messageId, callbackId);
            case CallbackData.FINISH_NO -> finishNo(session, messageId, callbackId);
            case CallbackData.NEW -> newTournament(session, userId, callbackId);
            default -> stale(session, callbackId);
        }
    }

    private void score(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callback, callbackId);
        if (tournament == null) {
            return;
        }
        Tournament updated = tournamentService.recordScore(
                tournament, callback.round(), callback.court(), new Score(callback.first(), callback.second()));
        sessions.save(session.withTournament(updated));
        show(session.chatId(), messageId, Screens.round(session.texts(), updated));
        gateway.answer(callbackId, null);
    }

    private void firstWon(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callback, callbackId);
        if (tournament == null) {
            return;
        }
        if (tournament.scoring().type() != ScoringType.RACE_TO) {
            stale(session, callbackId);
            return;
        }
        show(session.chatId(), messageId,
                Screens.scoreSecond(session.texts(), tournament, callback.round(), callback.court()));
        gateway.answer(callbackId, null);
    }

    private void edit(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callback, callbackId);
        if (tournament == null) {
            return;
        }
        Screen screen = tournament.scoring().type() == ScoringType.RACE_TO
                ? Screens.scoreFirst(session.texts(), tournament, callback.round(), callback.court())
                : Screens.scoreTotal(session.texts(), tournament, callback.round(), callback.court());
        show(session.chatId(), messageId, screen);
        gateway.answer(callbackId, null);
    }

    private void correct(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        Round target = finishedRound(tournament, callback.round());
        if (target == null) {
            stale(session, callbackId);
            return;
        }
        Screen screen = target.matches().size() == 1
                ? correctEntry(session.texts(), tournament, target.number(), target.matches().get(0).court())
                : Screens.correctRound(session.texts(), tournament, target.number());
        show(session.chatId(), messageId, screen);
        gateway.answer(callbackId, null);
    }

    private void correctCourt(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        Round target = finishedRound(tournament, callback.round());
        if (target == null || !hasCourt(target, callback.court())) {
            stale(session, callbackId);
            return;
        }
        show(session.chatId(), messageId,
                correctEntry(session.texts(), tournament, callback.round(), callback.court()));
        gateway.answer(callbackId, null);
    }

    private void correctScore(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        Round target = finishedRound(tournament, callback.round());
        if (target == null || !hasCourt(target, callback.court())) {
            stale(session, callbackId);
            return;
        }
        Tournament updated = tournamentService.correctScore(
                tournament, callback.round(), callback.court(), new Score(callback.first(), callback.second()));
        sessions.save(session.withTournament(updated));
        List<RoundLists.Page> pages = RoundLists.historyPages(session.texts(), updated);
        int page = RoundLists.pageOf(pages, callback.round());
        show(session.chatId(), messageId, RoundLists.historyScreen(session.texts(), pages, page));
        gateway.answer(callbackId, session.texts().get("answer.scoreCorrected"));
    }

    private void correctFirstWon(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        Round target = finishedRound(tournament, callback.round());
        if (target == null || !hasCourt(target, callback.court())) {
            stale(session, callbackId);
            return;
        }
        if (tournament.scoring().type() != ScoringType.RACE_TO) {
            stale(session, callbackId);
            return;
        }
        show(session.chatId(), messageId,
                Screens.correctSecond(session.texts(), tournament, callback.round(), callback.court()));
        gateway.answer(callbackId, null);
    }

    private static Screen correctEntry(Texts texts, Tournament tournament, int round, int court) {
        return tournament.scoring().type() == ScoringType.RACE_TO
                ? Screens.correctFirst(texts, tournament, round, court)
                : Screens.correctTotal(texts, tournament, round, court);
    }

    private static Round finishedRound(Tournament tournament, int number) {
        for (Round round : tournament.rounds()) {
            if (round.number() == number && round.isComplete()) {
                return round;
            }
        }
        return null;
    }

    private void next(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callback, callbackId);
        if (tournament == null) {
            return;
        }
        Tournament updated = tournamentService.nextRound(tournament);
        sessions.save(session.withTournament(updated));
        show(session.chatId(), messageId, Screens.round(session.texts(), updated));
        gateway.answer(callbackId, null);
    }

    private void results(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callback, callbackId);
        if (tournament == null) {
            return;
        }
        Round current = currentRound(tournament);
        if (tournament.mode() != Mode.AMERICANO
                || current.number() != tournament.schedule().size()
                || !current.isComplete()) {
            stale(session, callbackId);
            return;
        }
        finishTournament(session, messageId, callbackId);
    }

    private void table(ChatSession session, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        show(session.chatId(), messageId, Screens.table(session.texts(), tournament));
        gateway.answer(callbackId, null);
    }

    private void history(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        List<RoundLists.Page> pages = RoundLists.historyPages(session.texts(), tournament);
        int page = callback.round();
        if (page < 1 || page > pages.size()) {
            stale(session, callbackId);
            return;
        }
        show(session.chatId(), messageId, RoundLists.historyScreen(session.texts(), pages, page));
        gateway.answer(callbackId, null);
    }

    private void future(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        List<RoundLists.Page> pages = RoundLists.futurePages(session.texts(), tournament);
        int page = callback.round();
        if (page < 1 || page > pages.size()) {
            stale(session, callbackId);
            return;
        }
        show(session.chatId(), messageId, RoundLists.futureScreen(session.texts(), tournament, pages, page));
        gateway.answer(callbackId, null);
    }

    private void pick(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        if (tournament.mode() != Mode.AMERICANO || !RoundLists.hasResting(tournament)) {
            stale(session, callbackId);
            return;
        }
        Round current = currentRound(tournament);
        int target = callback.first();
        if (callback.round() != current.number()
                || target < 1
                || target > tournament.schedule().size()
                || target <= tournament.rounds().size()
                || RoundLists.control(tournament.schedule().get(target - 1)) != callback.second()) {
            stale(session, callbackId);
            return;
        }
        Tournament updated = tournamentService.chooseRound(tournament, target);
        sessions.save(session.withTournament(updated));
        show(session.chatId(), messageId, Screens.round(session.texts(), updated));
        gateway.answer(callbackId, null);
    }

    private void back(ChatSession session, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        show(session.chatId(), messageId, Screens.round(session.texts(), tournament));
        gateway.answer(callbackId, null);
    }

    private void finish(ChatSession session, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        show(session.chatId(), messageId, Screens.confirmFinish(session.texts(), tournament));
        gateway.answer(callbackId, null);
    }

    private void finishYes(ChatSession session, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        finishTournament(session, messageId, callbackId);
    }

    private void finishNo(ChatSession session, int messageId, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return;
        }
        show(session.chatId(), messageId, Screens.round(session.texts(), tournament));
        gateway.answer(callbackId, null);
    }

    private void newTournament(ChatSession session, long userId, String callbackId) {
        if (session.phase() != Phase.FINISHED) {
            stale(session, callbackId);
            return;
        }
        ChatSession fresh = new ChatSession(
                session.chatId(), userId, Phase.CHOOSE_MODE, null, null, null, null, List.of(), null,
                session.language());
        sessions.save(fresh);
        gateway.send(session.chatId(), Screens.chooseMode(fresh.texts()));
        gateway.answer(callbackId, null);
    }

    private void finishTournament(ChatSession session, int messageId, String callbackId) {
        Tournament updated = tournamentService.finish(session.tournament());
        ChatSession finished = session.withTournament(updated).withPhase(Phase.FINISHED);
        sessions.save(finished);
        gateway.answer(callbackId, null);
        Texts texts = finished.texts();
        sendHistory(texts, session.chatId(), updated);
        boolean photo = sendResults(texts, session.chatId(), updated);
        gateway.edit(session.chatId(), messageId, photo ? Screens.finished(texts) : Screens.results(texts, updated));
    }

    private void sendHistory(Texts texts, long chatId, Tournament tournament) {
        List<Screen> messages = RoundLists.historyMessages(RoundLists.historyPages(texts, tournament));
        if (messages.isEmpty()) {
            return;
        }
        try {
            for (Screen message : messages) {
                gateway.send(chatId, message);
            }
        } catch (RuntimeException | LinkageError e) {
            log.error("Failed to send round list to chat {}", chatId, e);
        }
    }

    private boolean sendResults(Texts texts, long chatId, Tournament tournament) {
        if (!hasFinishedRound(tournament)) {
            return false;
        }
        try {
            return gateway.sendPhoto(chatId, resultsImage.apply(tournament, texts),
                    Screens.resultsCaption(texts, tournament));
        } catch (RuntimeException | LinkageError e) {
            log.error("Failed to send results image to chat {}", chatId, e);
            return false;
        }
    }

    private static boolean hasFinishedRound(Tournament tournament) {
        for (Round round : tournament.rounds()) {
            if (round.isComplete()) {
                return true;
            }
        }
        return false;
    }

    private Tournament ready(ChatSession session, CallbackData callback, String callbackId) {
        Tournament tournament = ready(session, callbackId);
        if (tournament == null) {
            return null;
        }
        Round current = currentRound(tournament);
        if (callback.round() != current.number() || !hasCourt(current, callback.court())) {
            stale(session, callbackId);
            return null;
        }
        return tournament;
    }

    private Tournament ready(ChatSession session, String callbackId) {
        Tournament tournament = session.tournament();
        if (session.phase() != Phase.PLAYING || tournament == null || tournament.finished()
                || tournament.rounds().isEmpty()) {
            stale(session, callbackId);
            return null;
        }
        return tournament;
    }

    private static Round currentRound(Tournament tournament) {
        return tournament.rounds().get(tournament.rounds().size() - 1);
    }

    private static boolean hasCourt(Round round, int court) {
        if (court < 1) {
            return true;
        }
        for (Match match : round.matches()) {
            if (match.court() == court) {
                return true;
            }
        }
        return false;
    }

    private void show(long chatId, int messageId, Screen screen) {
        if (screen.forceReply()) {
            gateway.send(chatId, screen);
        } else {
            gateway.edit(chatId, messageId, screen);
        }
    }

    private void stale(ChatSession session, String callbackId) {
        gateway.answer(callbackId, session.texts().get("answer.stale"));
    }
}
