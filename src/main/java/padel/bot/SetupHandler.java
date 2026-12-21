package padel.bot;

import padel.domain.Mode;
import padel.domain.Scoring;
import padel.domain.ScoringType;
import padel.domain.Tournament;
import padel.engine.TournamentService;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.ChatSession;
import padel.session.Phase;
import padel.storage.SessionRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class SetupHandler {
    private static final int MIN_POINTS = 5;
    private static final int MAX_POINTS = 63;
    private static final int MIN_COURTS = 1;
    private static final int MAX_COURTS = 4;
    private static final int MIN_PLAYERS = 4;
    private static final int MAX_PLAYERS = 16;
    private static final int MAX_NAME_LENGTH = 30;
    private static final int MAX_NAME_SHOWN = 30;
    private static final int MAX_REASONS_SHOWN = 5;

    private final SessionRepository sessions;
    private final BotGateway gateway;
    private final TournamentService tournamentService;

    public SetupHandler(SessionRepository sessions, BotGateway gateway, TournamentService tournamentService) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        this.tournamentService = Objects.requireNonNull(tournamentService, "tournamentService");
    }

    public static boolean isStartCommand(String text) {
        return text != null && text.strip().matches("/start(@\\S+)?");
    }

    public void onStart(long chatId, long userId) {
        ChatSession existing = sessions.find(chatId).orElse(null);
        if (existing == null) {
            startLanguageChoice(chatId, userId);
            return;
        }
        if (existing.phase() == Phase.FINISHED) {
            startNewSetup(chatId, userId, existing.language());
            return;
        }
        if (existing.ownerId() != userId) {
            gateway.send(chatId, new Screen(
                    existing.texts().get("answer.notOwner"), List.of(), false));
            return;
        }
        if (existing.phase() == Phase.PLAYING) {
            gateway.send(chatId, Screens.confirmRestart(existing.texts()));
            return;
        }
        if (existing.phase() == Phase.CHOOSE_LANGUAGE) {
            gateway.send(chatId, Screens.chooseLanguage(existing.texts()));
            return;
        }
        startNewSetup(chatId, userId, existing.language());
    }

    private void startLanguageChoice(long chatId, long userId) {
        ChatSession fresh = new ChatSession(
                chatId, userId, Phase.CHOOSE_LANGUAGE, null, null, null, null, List.of(), null, null);
        sessions.save(fresh);
        gateway.send(chatId, Screens.chooseLanguage(fresh.texts()));
    }

    private void startNewSetup(long chatId, long userId, Language language) {
        ChatSession fresh = new ChatSession(
                chatId, userId, Phase.CHOOSE_MODE, null, null, null, null, List.of(), null, language);
        sessions.save(fresh);
        gateway.send(chatId, Screens.chooseMode(fresh.texts()));
    }

    public void onText(ChatSession session, String text) {
        switch (session.phase()) {
            case ENTER_POINTS -> enterPoints(session, text);
            case ENTER_PLAYERS -> enterPlayers(session, text);
            default -> {
            }
        }
    }

    public void onCallback(ChatSession session, long userId, CallbackData callback, int messageId, String callbackId) {
        switch (callback.action()) {
            case CallbackData.LANGUAGE -> openLanguage(session, messageId, callbackId);
            case CallbackData.LANGUAGE_RU, CallbackData.LANGUAGE_EN, CallbackData.LANGUAGE_ES ->
                    chooseLanguage(session, callback, messageId, callbackId);
            case CallbackData.MODE_AMERICANO, CallbackData.MODE_MEXICANO ->
                    chooseMode(session, callback, messageId, callbackId);
            case CallbackData.SCORING_RACE, CallbackData.SCORING_TOTAL ->
                    chooseScoring(session, callback, messageId, callbackId);
            case CallbackData.POINTS, CallbackData.POINTS_OTHER ->
                    choosePoints(session, callback, messageId, callbackId);
            case CallbackData.COURTS -> chooseCourts(session, callback, messageId, callbackId);
            case CallbackData.REMOVE -> remove(session, messageId, callbackId);
            case CallbackData.REMOVE_PLAYER -> removePlayer(session, callback, messageId, callbackId);
            case CallbackData.START -> start(session, messageId, callbackId);
            case CallbackData.BACK -> back(session, messageId, callbackId);
            case CallbackData.RESTART_YES -> restartYes(session, userId, messageId, callbackId);
            case CallbackData.RESTART_NO -> restartNo(session, messageId, callbackId);
            default -> stale(session, callbackId);
        }
    }

    private void openLanguage(ChatSession session, int messageId, String callbackId) {
        if (session.phase() != Phase.CHOOSE_MODE) {
            stale(session, callbackId);
            return;
        }
        sessions.save(session.withPhase(Phase.CHOOSE_LANGUAGE));
        showAfterPress(session.chatId(), messageId, Screens.chooseLanguage(session.texts()));
        gateway.answer(callbackId, null);
    }

    private void chooseLanguage(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        if (session.phase() != Phase.CHOOSE_LANGUAGE) {
            stale(session, callbackId);
            return;
        }
        Language language = switch (callback.action()) {
            case CallbackData.LANGUAGE_RU -> Language.RU;
            case CallbackData.LANGUAGE_EN -> Language.EN;
            default -> Language.ES;
        };
        ChatSession chosen = session.withLanguage(language).withPhase(Phase.CHOOSE_MODE);
        sessions.save(chosen);
        showAfterPress(session.chatId(), messageId, Screens.chooseMode(chosen.texts()));
        gateway.answer(callbackId, null);
    }

    private void chooseMode(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        if (session.phase() != Phase.CHOOSE_MODE) {
            stale(session, callbackId);
            return;
        }
        Mode mode = CallbackData.MODE_AMERICANO.equals(callback.action()) ? Mode.AMERICANO : Mode.MEXICANO;
        sessions.save(session.withMode(mode).withPhase(Phase.CHOOSE_SCORING));
        showAfterPress(session.chatId(), messageId, Screens.chooseScoring(session.texts()));
        gateway.answer(callbackId, null);
    }

    private void chooseScoring(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        if (session.phase() != Phase.CHOOSE_SCORING) {
            stale(session, callbackId);
            return;
        }
        ScoringType type = CallbackData.SCORING_RACE.equals(callback.action())
                ? ScoringType.RACE_TO : ScoringType.TOTAL;
        sessions.save(session.withScoringType(type).withPhase(Phase.CHOOSE_POINTS));
        showAfterPress(session.chatId(), messageId, Screens.choosePoints(session.texts(), type));
        gateway.answer(callbackId, null);
    }

    private void choosePoints(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        if (session.phase() != Phase.CHOOSE_POINTS) {
            stale(session, callbackId);
            return;
        }
        if (CallbackData.POINTS_OTHER.equals(callback.action())) {
            sessions.save(session.withPhase(Phase.ENTER_POINTS));
            showAfterPress(session.chatId(), messageId, Screens.enterPoints(session.texts()));
            gateway.answer(callbackId, null);
            return;
        }
        int points = callback.first();
        if (!validPoints(session.scoringType(), points)) {
            gateway.answer(callbackId, pointsHint(session.texts(), session.scoringType()));
            return;
        }
        sessions.save(session.withPoints(points).withPhase(Phase.CHOOSE_COURTS));
        showAfterPress(session.chatId(), messageId, Screens.chooseCourts(session.texts()));
        gateway.answer(callbackId, null);
    }

    private void chooseCourts(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        if (session.phase() != Phase.CHOOSE_COURTS) {
            stale(session, callbackId);
            return;
        }
        int courts = callback.first();
        if (courts < MIN_COURTS || courts > MAX_COURTS) {
            stale(session, callbackId);
            return;
        }
        sessions.save(session.withCourts(courts).withPhase(Phase.ENTER_PLAYERS));
        showAfterPress(session.chatId(), messageId, Screens.enterPlayers(session.texts(), session.names()));
        gateway.answer(callbackId, null);
    }

    private void remove(ChatSession session, int messageId, String callbackId) {
        if (session.phase() != Phase.ENTER_PLAYERS || session.names().isEmpty()) {
            stale(session, callbackId);
            return;
        }
        showAfterPress(session.chatId(), messageId, Screens.removePlayer(session.texts(), session.names()));
        gateway.answer(callbackId, null);
    }

    private void removePlayer(ChatSession session, CallbackData callback, int messageId, String callbackId) {
        if (session.phase() != Phase.ENTER_PLAYERS) {
            stale(session, callbackId);
            return;
        }
        List<String> names = session.names();
        if (callback.second() != names.size() || callback.first() >= names.size()) {
            stale(session, callbackId);
            return;
        }
        List<String> remaining = new ArrayList<>(names);
        remaining.remove(callback.first());
        sessions.save(session.withNames(remaining));
        showAfterPress(session.chatId(), messageId, Screens.enterPlayers(session.texts(), remaining));
        gateway.answer(callbackId, null);
    }

    private void start(ChatSession session, int messageId, String callbackId) {
        if (session.phase() != Phase.ENTER_PLAYERS
                || session.mode() == null
                || session.scoringType() == null
                || session.points() == null
                || session.courts() == null
                || session.names().size() < MIN_PLAYERS
                || session.names().size() > MAX_PLAYERS) {
            stale(session, callbackId);
            return;
        }
        Scoring scoring = new Scoring(session.scoringType(), session.points());
        Tournament tournament = tournamentService.start(session.mode(), scoring, session.courts(), session.names());
        ChatSession playing = session.withTournament(tournament).withPhase(Phase.PLAYING);
        sessions.save(playing);
        showAfterPress(session.chatId(), messageId, Screens.round(playing.texts(), tournament));
        gateway.answer(callbackId, null);
    }

    private void back(ChatSession session, int messageId, String callbackId) {
        if (session.phase() != Phase.ENTER_PLAYERS) {
            stale(session, callbackId);
            return;
        }
        showAfterPress(session.chatId(), messageId, Screens.enterPlayers(session.texts(), session.names()));
        gateway.answer(callbackId, null);
    }

    private void restartYes(ChatSession session, long userId, int messageId, String callbackId) {
        if (session.phase() != Phase.PLAYING) {
            stale(session, callbackId);
            return;
        }
        ChatSession fresh = new ChatSession(
                session.chatId(), userId, Phase.CHOOSE_MODE, null, null, null, null, List.of(), null,
                session.language());
        sessions.save(fresh);
        showAfterPress(session.chatId(), messageId, Screens.chooseMode(fresh.texts()));
        gateway.answer(callbackId, null);
    }

    private void restartNo(ChatSession session, int messageId, String callbackId) {
        if (session.phase() != Phase.PLAYING || session.tournament() == null) {
            stale(session, callbackId);
            return;
        }
        showAfterPress(session.chatId(), messageId, Screens.round(session.texts(), session.tournament()));
        gateway.answer(callbackId, null);
    }

    private void enterPoints(ChatSession session, String text) {
        Integer points = parsePoints(session.scoringType(), text);
        if (points == null) {
            gateway.send(session.chatId(), pointsHintScreen(session.texts(), session.scoringType()));
            return;
        }
        sessions.save(session.withPoints(points).withPhase(Phase.CHOOSE_COURTS));
        gateway.send(session.chatId(), Screens.chooseCourts(session.texts()));
    }

    private void enterPlayers(ChatSession session, String text) {
        Texts texts = session.texts();
        List<String> names = new ArrayList<>(session.names());
        List<String> rejected = new ArrayList<>();
        for (String line : text.split("\\R", -1)) {
            String name = line.strip();
            if (name.isEmpty()) {
                continue;
            }
            String reason = rejectionReason(texts, names, name);
            if (reason != null) {
                rejected.add(rejectionLine(texts, name, reason));
                continue;
            }
            names.add(name);
        }
        if (!names.equals(session.names())) {
            sessions.save(session.withNames(names));
        }
        Screen screen = Screens.enterPlayers(texts, names);
        if (!rejected.isEmpty()) {
            screen = withRejections(screen, rejectionsText(texts, rejected));
        }
        gateway.send(session.chatId(), screen);
    }

    private static Screen withRejections(Screen screen, String rejections) {
        String prefix = rejections + "\n\n";
        List<TextStyle> styles = new ArrayList<>(screen.styles().size());
        for (TextStyle style : screen.styles()) {
            styles.add(new TextStyle(style.kind(), prefix.length() + style.offset(), style.length()));
        }
        return new Screen(prefix + screen.text(), screen.rows(), screen.forceReply(), styles);
    }

    private static String rejectionLine(Texts texts, String name, String reason) {
        return texts.get("reject.line", shortName(name), reason);
    }

    private static String shortName(String name) {
        return name.length() <= MAX_NAME_SHOWN ? name : name.substring(0, MAX_NAME_SHOWN) + "…";
    }

    private static String rejectionsText(Texts texts, List<String> rejected) {
        StringBuilder text = new StringBuilder();
        int shown = Math.min(rejected.size(), MAX_REASONS_SHOWN);
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                text.append('\n');
            }
            text.append(rejected.get(i));
        }
        if (rejected.size() > MAX_REASONS_SHOWN) {
            if (shown > 0) {
                text.append('\n');
            }
            text.append(texts.get("reject.more", rejected.size() - MAX_REASONS_SHOWN));
        }
        return text.toString();
    }

    private static String rejectionReason(Texts texts, List<String> names, String name) {
        if (name.length() > MAX_NAME_LENGTH) {
            return texts.get("reject.tooLong", MAX_NAME_LENGTH);
        }
        for (String existing : names) {
            if (existing.equalsIgnoreCase(name)) {
                return texts.get("reject.duplicate");
            }
        }
        if (names.size() >= MAX_PLAYERS) {
            return texts.get("reject.tooMany", MAX_PLAYERS);
        }
        return null;
    }

    private static Integer parsePoints(ScoringType type, String text) {
        if (text == null) {
            return null;
        }
        int points;
        try {
            points = Integer.parseInt(text.strip());
        } catch (NumberFormatException e) {
            return null;
        }
        return validPoints(type, points) ? points : null;
    }

    private static boolean validPoints(ScoringType type, int points) {
        if (points < MIN_POINTS || points > MAX_POINTS) {
            return false;
        }
        return type != ScoringType.TOTAL || points % 2 != 0;
    }

    private static String pointsHint(Texts texts, ScoringType type) {
        return type == ScoringType.TOTAL
                ? texts.get("points.hintTotal", MIN_POINTS, MAX_POINTS)
                : texts.get("points.hintRace", MIN_POINTS, MAX_POINTS);
    }

    private static Screen pointsHintScreen(Texts texts, ScoringType type) {
        return new Screen(pointsHint(texts, type), List.of(), true);
    }

    private void showAfterPress(long chatId, int messageId, Screen screen) {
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
