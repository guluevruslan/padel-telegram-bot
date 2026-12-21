package padel.bot;

import padel.domain.Mode;
import padel.domain.ScoringType;

import java.util.Map;
import java.util.Optional;

public record CallbackData(String action, int round, int court, int first, int second) {
    public static final String LANGUAGE = "language";
    public static final String LANGUAGE_RU = "language_ru";
    public static final String LANGUAGE_EN = "language_en";
    public static final String LANGUAGE_ES = "language_es";
    public static final String MODE_AMERICANO = "mode_americano";
    public static final String MODE_MEXICANO = "mode_mexicano";
    public static final String SCORING_RACE = "scoring_race";
    public static final String SCORING_TOTAL = "scoring_total";
    public static final String POINTS = "points";
    public static final String POINTS_OTHER = "points_other";
    public static final String COURTS = "courts";
    public static final String REMOVE = "remove";
    public static final String REMOVE_PLAYER = "remove_player";
    public static final String START = "start";
    public static final String SCORE = "score";
    public static final String FIRST_WON = "first_won";
    public static final String EDIT = "edit";
    public static final String CORRECT = "correct";
    public static final String CORRECT_COURT = "correct_court";
    public static final String CORRECT_SCORE = "correct_score";
    public static final String CORRECT_FIRST_WON = "correct_first_won";
    public static final String NEXT = "next";
    public static final String RESULTS = "results";
    public static final String TABLE = "table";
    public static final String HISTORY = "history";
    public static final String FUTURE = "future";
    public static final String PICK = "pick";
    public static final String BACK = "back";
    public static final String FINISH = "finish";
    public static final String FINISH_YES = "finish_yes";
    public static final String FINISH_NO = "finish_no";
    public static final String RESTART_YES = "restart_yes";
    public static final String RESTART_NO = "restart_no";
    public static final String NEW = "new";

    private static final Map<String, Integer> ARITY = Map.ofEntries(
            Map.entry(LANGUAGE, 0),
            Map.entry(LANGUAGE_RU, 0),
            Map.entry(LANGUAGE_EN, 0),
            Map.entry(LANGUAGE_ES, 0),
            Map.entry(MODE_AMERICANO, 0),
            Map.entry(MODE_MEXICANO, 0),
            Map.entry(SCORING_RACE, 0),
            Map.entry(SCORING_TOTAL, 0),
            Map.entry(POINTS_OTHER, 0),
            Map.entry(REMOVE, 0),
            Map.entry(START, 0),
            Map.entry(TABLE, 0),
            Map.entry(HISTORY, 1),
            Map.entry(FUTURE, 1),
            Map.entry(PICK, 3),
            Map.entry(BACK, 0),
            Map.entry(FINISH, 0),
            Map.entry(FINISH_YES, 0),
            Map.entry(FINISH_NO, 0),
            Map.entry(RESTART_YES, 0),
            Map.entry(RESTART_NO, 0),
            Map.entry(NEW, 0),
            Map.entry(POINTS, 1),
            Map.entry(COURTS, 1),
            Map.entry(REMOVE_PLAYER, 2),
            Map.entry(NEXT, 1),
            Map.entry(RESULTS, 1),
            Map.entry(EDIT, 2),
            Map.entry(FIRST_WON, 2),
            Map.entry(SCORE, 4),
            Map.entry(CORRECT, 1),
            Map.entry(CORRECT_COURT, 2),
            Map.entry(CORRECT_FIRST_WON, 2),
            Map.entry(CORRECT_SCORE, 4));

    public CallbackData {
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("action must not be blank");
        }
    }

    public static String mode(Mode mode) {
        return mode == Mode.AMERICANO ? MODE_AMERICANO : MODE_MEXICANO;
    }

    public static String scoring(ScoringType type) {
        return type == ScoringType.RACE_TO ? SCORING_RACE : SCORING_TOTAL;
    }

    public static String points(int points) {
        return join(POINTS, positive(points));
    }

    public static String pointsOther() {
        return POINTS_OTHER;
    }

    public static String courts(int courts) {
        return join(COURTS, positive(courts));
    }

    public static String remove() {
        return REMOVE;
    }

    public static String removePlayer(int index, int total) {
        if (total < 1) {
            throw new IllegalArgumentException("total must be >= 1: " + total);
        }
        if (index < 0 || index >= total) {
            throw new IllegalArgumentException("index must be in [0, " + total + "): " + index);
        }
        return join(REMOVE_PLAYER, index, total);
    }

    public static String start() {
        return START;
    }

    public static String firstWon(int round, int court) {
        return join(FIRST_WON, positive(round), positive(court));
    }

    public static String score(int round, int court, int first, int second) {
        return join(SCORE, positive(round), positive(court), nonNegative(first), nonNegative(second));
    }

    public static String edit(int round, int court) {
        return join(EDIT, positive(round), positive(court));
    }

    public static String correct(int round) {
        return join(CORRECT, positive(round));
    }

    public static String correctCourt(int round, int court) {
        return join(CORRECT_COURT, positive(round), positive(court));
    }

    public static String correctScore(int round, int court, int first, int second) {
        return join(CORRECT_SCORE, positive(round), positive(court), nonNegative(first), nonNegative(second));
    }

    public static String correctFirstWon(int round, int court) {
        return join(CORRECT_FIRST_WON, positive(round), positive(court));
    }

    public static String next(int round) {
        return join(NEXT, positive(round));
    }

    public static String results(int round) {
        return join(RESULTS, positive(round));
    }

    public static String table() {
        return TABLE;
    }

    public static String history(int page) {
        return join(HISTORY, positive(page));
    }

    public static String future(int page) {
        return join(FUTURE, positive(page));
    }

    public static String pick(int round, int chosen, int control) {
        return join(PICK, positive(round), positive(chosen), nonNegative(control));
    }

    public static String back() {
        return BACK;
    }

    public static String finish() {
        return FINISH;
    }

    public static String finishYes() {
        return FINISH_YES;
    }

    public static String finishNo() {
        return FINISH_NO;
    }

    public static String restartYes() {
        return RESTART_YES;
    }

    public static String restartNo() {
        return RESTART_NO;
    }

    public static String newTournament() {
        return NEW;
    }

    public static Optional<CallbackData> parse(String data) {
        if (data == null) {
            return Optional.empty();
        }
        String[] parts = data.split(":", -1);
        String action = parts[0];
        Integer arity = ARITY.get(action);
        if (arity == null || parts.length != arity + 1) {
            return Optional.empty();
        }
        int[] args = new int[arity];
        for (int i = 0; i < arity; i++) {
            int value;
            try {
                value = Integer.parseInt(parts[i + 1]);
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
            if (value < 0) {
                return Optional.empty();
            }
            args[i] = value;
        }
        if (!valid(action, args)) {
            return Optional.empty();
        }
        return Optional.of(build(action, args));
    }

    private static boolean valid(String action, int[] args) {
        return switch (action) {
            case POINTS, COURTS, NEXT, RESULTS, HISTORY, FUTURE, CORRECT -> args[0] >= 1;
            case PICK -> args[0] >= 1 && args[1] >= 1;
            case REMOVE_PLAYER -> args[1] >= 1 && args[0] < args[1];
            case EDIT, FIRST_WON, CORRECT_COURT, CORRECT_FIRST_WON -> args[0] >= 1 && args[1] >= 1;
            case SCORE, CORRECT_SCORE -> args[0] >= 1 && args[1] >= 1;
            default -> true;
        };
    }

    private static CallbackData build(String action, int[] args) {
        return switch (action) {
            case NEXT, RESULTS, HISTORY, FUTURE, CORRECT -> new CallbackData(action, args[0], -1, -1, -1);
            case PICK -> new CallbackData(action, args[0], -1, args[1], args[2]);
            case POINTS, COURTS -> new CallbackData(action, -1, -1, args[0], -1);
            case REMOVE_PLAYER -> new CallbackData(action, -1, -1, args[0], args[1]);
            case EDIT, FIRST_WON, CORRECT_COURT, CORRECT_FIRST_WON -> new CallbackData(action, args[0], args[1], -1, -1);
            case SCORE, CORRECT_SCORE -> new CallbackData(action, args[0], args[1], args[2], args[3]);
            default -> new CallbackData(action, -1, -1, -1, -1);
        };
    }

    private static String join(String action, int... args) {
        StringBuilder data = new StringBuilder(action);
        for (int arg : args) {
            data.append(':').append(arg);
        }
        return data.toString();
    }

    private static int positive(int value) {
        if (value < 1) {
            throw new IllegalArgumentException("value must be >= 1: " + value);
        }
        return value;
    }

    private static int nonNegative(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("value must be >= 0: " + value);
        }
        return value;
    }

}
