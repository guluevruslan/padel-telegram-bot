package padel.bot;

import padel.engine.TournamentException;
import padel.engine.TournamentService;
import padel.i18n.Language;
import padel.i18n.Texts;
import padel.session.ChatSession;
import padel.session.Phase;
import padel.storage.SessionRepository;

import java.util.List;
import java.util.Objects;
import java.util.Random;

public final class BotController {
    private static final Texts RU_TEXTS = Texts.of(Language.RU);

    private final SessionRepository sessions;
    private final BotGateway gateway;
    private final SetupHandler setupHandler;
    private final PlayHandler playHandler;

    public BotController(SessionRepository sessions, BotGateway gateway, Random random) {
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        TournamentService tournamentService = new TournamentService(Objects.requireNonNull(random, "random"));
        this.setupHandler = new SetupHandler(sessions, gateway, tournamentService);
        this.playHandler = new PlayHandler(sessions, gateway, tournamentService);
    }

    public void onText(long chatId, long userId, String text) {
        if (text == null) {
            return;
        }
        if (SetupHandler.isStartCommand(text)) {
            setupHandler.onStart(chatId, userId);
            return;
        }
        ChatSession session = sessions.find(chatId).orElse(null);
        if (session == null || session.phase() == Phase.FINISHED || session.ownerId() != userId) {
            return;
        }
        if (!isSetupPhase(session.phase())) {
            return;
        }
        try {
            setupHandler.onText(session, text);
        } catch (TournamentException e) {
            gateway.send(chatId, new Screen(session.texts().get(e.key(), e.args()), List.of(), false));
        }
    }

    public void onCallback(long chatId, long userId, int messageId, String callbackId, String data) {
        CallbackData callback = CallbackData.parse(data).orElse(null);
        ChatSession session = sessions.find(chatId).orElse(null);
        if (callback == null || session == null) {
            gateway.answer(callbackId, session == null
                    ? RU_TEXTS.get("answer.stale")
                    : session.texts().get("answer.stale"));
            return;
        }
        if (session.phase() != Phase.FINISHED && session.ownerId() != userId) {
            gateway.answer(callbackId, session.texts().get("answer.notOwner"));
            return;
        }
        if (isSetupPhase(session.phase()) || isSetupAction(callback.action())) {
            try {
                setupHandler.onCallback(session, userId, callback, messageId, callbackId);
            } catch (TournamentException e) {
                gateway.answer(callbackId, session.texts().get(e.key(), e.args()));
            }
            return;
        }
        try {
            playHandler.onCallback(session, userId, callback, messageId, callbackId);
        } catch (TournamentException e) {
            gateway.answer(callbackId, session.texts().get(e.key(), e.args()));
        }
    }

    private static boolean isSetupPhase(Phase phase) {
        return switch (phase) {
            case CHOOSE_LANGUAGE, CHOOSE_MODE, CHOOSE_SCORING, CHOOSE_POINTS,
                    ENTER_POINTS, CHOOSE_COURTS, ENTER_PLAYERS -> true;
            case PLAYING, FINISHED -> false;
        };
    }

    private static boolean isSetupAction(String action) {
        return switch (action) {
            case CallbackData.LANGUAGE, CallbackData.LANGUAGE_RU,
                    CallbackData.LANGUAGE_EN, CallbackData.LANGUAGE_ES,
                    CallbackData.MODE_AMERICANO, CallbackData.MODE_MEXICANO,
                    CallbackData.SCORING_RACE, CallbackData.SCORING_TOTAL,
                    CallbackData.POINTS, CallbackData.POINTS_OTHER, CallbackData.COURTS,
                    CallbackData.REMOVE, CallbackData.REMOVE_PLAYER, CallbackData.START,
                    CallbackData.RESTART_YES, CallbackData.RESTART_NO -> true;
            default -> false;
        };
    }
}
