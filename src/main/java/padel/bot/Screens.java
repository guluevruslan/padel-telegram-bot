package padel.bot;

import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.ScoringType;
import padel.domain.Standing;
import padel.domain.Standings;
import padel.domain.Tournament;
import padel.i18n.Texts;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Screens {
    private static final int MAX_BUTTONS_IN_ROW = 8;
    private static final int MAX_NAME_BUTTONS_IN_ROW = 2;
    private static final int MIN_PLAYERS = 4;
    private static final int MAX_PLAYERS = 16;
    private static final String[] MEDALS = {"🥇", "🥈", "🥉"};

    private Screens() {
    }

    public static Screen chooseLanguage(Texts texts) {
        return new Screen(texts.get("screen.chooseLanguage"), List.of(
                List.of(new Button(texts.get("button.languageRu"), CallbackData.LANGUAGE_RU)),
                List.of(new Button(texts.get("button.languageEn"), CallbackData.LANGUAGE_EN)),
                List.of(new Button(texts.get("button.languageEs"), CallbackData.LANGUAGE_ES))),
                false);
    }

    public static Screen chooseMode(Texts texts) {
        return new Screen(texts.get("screen.chooseMode"), List.of(
                List.of(
                        new Button(texts.get("mode.americano"), CallbackData.mode(Mode.AMERICANO)),
                        new Button(texts.get("mode.mexicano"), CallbackData.mode(Mode.MEXICANO))),
                List.of(new Button(texts.get("button.language"), CallbackData.LANGUAGE))),
                false);
    }

    public static Screen chooseScoring(Texts texts) {
        return new Screen(texts.get("screen.chooseScoring"), List.of(
                List.of(
                        new Button(texts.get("scoring.raceTo"), CallbackData.scoring(ScoringType.RACE_TO)),
                        new Button(texts.get("scoring.total"), CallbackData.scoring(ScoringType.TOTAL)))),
                false);
    }

    public static Screen choosePoints(Texts texts, ScoringType type) {
        Objects.requireNonNull(type, "type");
        String text = type == ScoringType.RACE_TO
                ? texts.get("screen.choosePointsRace")
                : texts.get("screen.choosePointsTotal");
        int[] options = type == ScoringType.RACE_TO
                ? new int[] {16, 21, 24}
                : new int[] {15, 21, 25, 31};
        List<Button> buttons = new ArrayList<>();
        for (int option : options) {
            buttons.add(new Button(String.valueOf(option), CallbackData.points(option)));
        }
        buttons.add(new Button(texts.get("button.other"), CallbackData.pointsOther()));
        return new Screen(text, List.of(List.copyOf(buttons)), false);
    }

    public static Screen enterPoints(Texts texts) {
        return new Screen(
                texts.get("screen.enterPoints"),
                List.of(),
                true);
    }

    public static Screen chooseCourts(Texts texts) {
        List<Button> buttons = new ArrayList<>();
        for (int court = 1; court <= 4; court++) {
            buttons.add(new Button(String.valueOf(court), CallbackData.courts(court)));
        }
        return new Screen(texts.get("screen.chooseCourts"), List.of(List.copyOf(buttons)), false);
    }

    public static Screen enterPlayers(Texts texts, List<String> names) {
        String header = names.isEmpty()
                ? texts.get("players.headerAsk")
                : texts.get("players.headerCount", names.size());
        StringBuilder text = new StringBuilder(header);
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, header.length()));
        if (names.isEmpty()) {
            text.append("\n\n")
                    .append(texts.get("players.instruction", MIN_PLAYERS, MAX_PLAYERS))
                    .append("\n\n");
            String example = texts.get("players.example");
            int exampleStart = text.length();
            text.append(example);
            styles.add(new TextStyle(TextStyle.Kind.PRE, exampleStart, example.length()));
            text.append("\n\n").append(texts.get("players.oneByOne"));
        } else {
            if (names.size() < MIN_PLAYERS) {
                text.append(" (").append(texts.get("players.needCount", MIN_PLAYERS, MAX_PLAYERS)).append(')');
            }
            text.append("\n\n").append(playerList(names)).append("\n\n").append(moreNamesHint(texts, names.size()));
        }
        List<Button> buttons = new ArrayList<>();
        if (!names.isEmpty()) {
            buttons.add(new Button(texts.get("button.removePlayer"), CallbackData.remove()));
        }
        if (names.size() >= MIN_PLAYERS) {
            buttons.add(new Button(texts.get("button.start"), CallbackData.start()));
        }
        return new Screen(text.toString(), rows(buttons), buttons.isEmpty(), styles);
    }

    private static String moreNamesHint(Texts texts, int count) {
        if (count >= MAX_PLAYERS) {
            return texts.get("players.hintMax", texts.get("button.start"));
        }
        if (count >= MIN_PLAYERS) {
            return texts.get("players.hintMore", texts.get("button.start"));
        }
        return texts.get("players.hintMoreLines");
    }

    public static Screen removePlayer(Texts texts, List<String> names) {
        if (names.isEmpty()) {
            throw new IllegalArgumentException("no players to remove");
        }
        List<Button> buttons = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            buttons.add(new Button(
                    texts.get("button.removePlayerName", names.get(i)),
                    CallbackData.removePlayer(i, names.size())));
        }
        Button back = new Button(texts.get("button.back"), CallbackData.back());
        return new Screen(
                texts.get("players.removeAsk") + "\n\n" + texts.get("players.listLabel") + "\n" + playerList(names),
                withBackRow(rows(buttons, MAX_NAME_BUTTONS_IN_ROW), back),
                false);
    }

    public static Screen confirmFinish(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        return new Screen(confirmFinishText(texts, tournament), List.of(
                List.of(
                        new Button(texts.get("button.yes"), CallbackData.finishYes()),
                        new Button(texts.get("button.no"), CallbackData.finishNo()))),
                false);
    }

    private static String confirmFinishText(Texts texts, Tournament tournament) {
        if (tournament.rounds().isEmpty()) {
            return texts.get("finish.confirm");
        }
        Round last = tournament.rounds().get(tournament.rounds().size() - 1);
        if (last.isComplete()) {
            return texts.get("finish.confirm");
        }
        if (!hasScore(last)) {
            return texts.get("finish.noScore", last.number());
        }
        if (tournament.mode() == Mode.MEXICANO) {
            List<String> courts = new ArrayList<>();
            for (Match match : last.matches()) {
                if (match.score() == null) {
                    courts.add(texts.get("finish.courtNoScore", match.court()));
                }
            }
            return texts.get("finish.mexicanoPartial", last.number(), String.join(", ", courts));
        }
        StringBuilder text = new StringBuilder(texts.get("finish.americanoPartial", last.number()));
        for (Match match : last.matches()) {
            if (match.score() == null) {
                continue;
            }
            text.append('\n').append(texts.get("finish.lostLine", match.court(),
                    pairText(match.first()), pairText(match.second()),
                    match.score().first(), match.score().second()));
        }
        return text.toString();
    }

    private static boolean hasScore(Round round) {
        for (Match match : round.matches()) {
            if (match.score() != null) {
                return true;
            }
        }
        return false;
    }

    public static Screen confirmRestart(Texts texts) {
        return new Screen(texts.get("screen.confirmRestart"), List.of(
                List.of(
                        new Button(texts.get("button.yes"), CallbackData.restartYes()),
                        new Button(texts.get("button.no"), CallbackData.restartNo()))),
                false);
    }

    public static Screen round(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        Round round = currentRound(tournament);
        StringBuilder text = new StringBuilder(roundTitle(texts, tournament, round.number()));
        for (Match match : round.matches()) {
            text.append("\n\n").append(texts.get("court.label", match.court())).append('\n')
                    .append(pairText(match.first())).append(" — ").append(pairText(match.second()))
                    .append("\n").append(texts.get("round.score", scoreText(texts, match)));
        }
        if (!round.resting().isEmpty()) {
            text.append("\n\n").append(texts.get("round.resting", restingText(round)));
        }

        List<List<Button>> rows = new ArrayList<>();
        List<Button> courtButtons = new ArrayList<>();
        for (Match match : round.matches()) {
            courtButtons.add(new Button(
                    texts.get("button.editCourt", match.court()),
                    CallbackData.edit(round.number(), match.court())));
        }
        rows.add(List.copyOf(courtButtons));
        boolean lastAmericanoRoundComplete = round.isComplete()
                && tournament.mode() == Mode.AMERICANO
                && round.number() >= tournament.schedule().size();
        List<Button> controlButtons = new ArrayList<>();
        controlButtons.add(new Button(texts.get("button.table"), CallbackData.table()));
        if (!lastAmericanoRoundComplete) {
            controlButtons.add(new Button(texts.get("button.finish"), CallbackData.finish()));
        }
        rows.add(List.copyOf(controlButtons));
        List<Button> listButtons = new ArrayList<>();
        if (hasFinishedRound(tournament)) {
            int lastPage = RoundLists.historyPages(texts, tournament).size();
            listButtons.add(new Button(texts.get("button.history"), CallbackData.history(lastPage)));
        }
        if (hasFutureRound(tournament)) {
            listButtons.add(new Button(texts.get("button.future"), CallbackData.future(1)));
        }
        if (!listButtons.isEmpty()) {
            rows.add(List.copyOf(listButtons));
        }
        if (round.isComplete()) {
            if (lastAmericanoRoundComplete) {
                rows.add(List.of(new Button(texts.get("button.results"), CallbackData.results(round.number()))));
            } else {
                rows.add(List.of(new Button(texts.get("button.next"), CallbackData.next(round.number()))));
            }
        }
        return new Screen(text.toString(), List.copyOf(rows), false);
    }

    public static Screen correctRound(Texts texts, Tournament tournament, int round) {
        Objects.requireNonNull(tournament, "tournament");
        Round target = round(tournament, round);
        StringBuilder text = new StringBuilder(texts.get("round.title", target.number()));
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, text.length()));
        for (Match match : target.matches()) {
            text.append('\n').append(texts.get("court.label", match.court())).append(": ")
                    .append(pairText(match.first())).append(" — ").append(pairText(match.second()))
                    .append(", ");
            int scoreStart = text.length();
            text.append(scoreText(texts, match));
            styles.add(new TextStyle(TextStyle.Kind.BOLD, scoreStart, text.length() - scoreStart));
        }
        text.append("\n\n");
        if (pairsFixed(tournament, target.number())) {
            text.append(texts.get("round.pairsFixed")).append("\n\n");
        }
        text.append(texts.get("round.chooseCourt"));

        List<Button> courtButtons = new ArrayList<>();
        for (Match match : target.matches()) {
            courtButtons.add(new Button(
                    texts.get("button.editCourt", match.court()),
                    CallbackData.correctCourt(target.number(), match.court())));
        }
        List<List<Button>> rows = new ArrayList<>();
        rows.add(List.copyOf(courtButtons));
        rows.add(List.of(new Button(
                texts.get("button.backList"),
                CallbackData.history(RoundLists.pageOf(RoundLists.historyPages(texts, tournament), target.number())))));
        return new Screen(text.toString(), List.copyOf(rows), false, styles);
    }

    public static Screen scoreTotal(Texts texts, Tournament tournament, int round, int court) {
        return scoreTotal(texts, tournament, round, court, false);
    }

    public static Screen correctTotal(Texts texts, Tournament tournament, int round, int court) {
        return scoreTotal(texts, tournament, round, court, true);
    }

    private static Screen scoreTotal(Texts texts, Tournament tournament, int round, int court, boolean correct) {
        Match match = match(tournament, round, court);
        int points = tournament.scoring().points();
        List<Button> buttons = new ArrayList<>();
        for (int value = 0; value <= points; value++) {
            buttons.add(new Button(
                    String.valueOf(value),
                    correct
                            ? CallbackData.correctScore(round, court, value, points - value)
                            : CallbackData.score(round, court, value, points - value)));
        }
        return new Screen(
                entryText(texts, tournament, round, match, correct)
                        + "\n\n" + texts.get("score.enterFirst", pairText(match.first())),
                withBackRow(rows(buttons), entryBack(texts, tournament, round, correct)),
                false);
    }

    public static Screen scoreFirst(Texts texts, Tournament tournament, int round, int court) {
        return scoreFirst(texts, tournament, round, court, false);
    }

    public static Screen correctFirst(Texts texts, Tournament tournament, int round, int court) {
        return scoreFirst(texts, tournament, round, court, true);
    }

    private static Screen scoreFirst(Texts texts, Tournament tournament, int round, int court, boolean correct) {
        Match match = match(tournament, round, court);
        int points = tournament.scoring().points();
        List<Button> buttons = new ArrayList<>();
        for (int value = 0; value < points; value++) {
            buttons.add(new Button(
                    String.valueOf(value),
                    correct
                            ? CallbackData.correctScore(round, court, value, points)
                            : CallbackData.score(round, court, value, points)));
        }
        buttons.add(new Button(
                String.valueOf(points),
                correct
                        ? CallbackData.correctFirstWon(round, court)
                        : CallbackData.firstWon(round, court)));
        return new Screen(
                entryText(texts, tournament, round, match, correct)
                        + "\n\n" + texts.get("score.enterFirst", pairText(match.first())),
                withBackRow(rows(buttons), entryBack(texts, tournament, round, correct)),
                false);
    }

    public static Screen scoreSecond(Texts texts, Tournament tournament, int round, int court) {
        return scoreSecond(texts, tournament, round, court, false);
    }

    public static Screen correctSecond(Texts texts, Tournament tournament, int round, int court) {
        return scoreSecond(texts, tournament, round, court, true);
    }

    private static Screen scoreSecond(Texts texts, Tournament tournament, int round, int court, boolean correct) {
        Match match = match(tournament, round, court);
        int points = tournament.scoring().points();
        List<Button> buttons = new ArrayList<>();
        for (int value = 0; value < points; value++) {
            buttons.add(new Button(
                    String.valueOf(value),
                    correct
                            ? CallbackData.correctScore(round, court, points, value)
                            : CallbackData.score(round, court, points, value)));
        }
        return new Screen(
                entryText(texts, tournament, round, match, correct)
                        + "\n\n" + texts.get("score.secondLead", pairText(match.first()), points)
                        + "\n" + texts.get("score.enterFirst", pairText(match.second())),
                withBackRow(rows(buttons), entryBack(texts, tournament, round, correct)),
                false);
    }

    private static String entryText(Texts texts, Tournament tournament, int round, Match match, boolean correct) {
        StringBuilder text = new StringBuilder(texts.get("court.label", match.court())).append('\n')
                .append(pairText(match.first())).append(" — ").append(pairText(match.second()));
        if (correct && pairsFixed(tournament, round)) {
            text.append("\n\n").append(texts.get("round.pairsFixed"));
        }
        return text.toString();
    }

    private static Button entryBack(Texts texts, Tournament tournament, int round, boolean correct) {
        if (!correct) {
            return new Button(texts.get("button.backRound"), CallbackData.back());
        }
        String data = round(tournament, round).matches().size() == 1
                ? CallbackData.history(RoundLists.pageOf(RoundLists.historyPages(texts, tournament), round))
                : CallbackData.correct(round);
        return new Button(texts.get("button.back"), data);
    }

    private static boolean pairsFixed(Tournament tournament, int round) {
        return tournament.mode() == Mode.MEXICANO && round != currentRound(tournament).number();
    }

    public static Screen table(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        Button back = new Button(texts.get("button.backRound"), CallbackData.back());
        return tableScreen(
                texts,
                texts.get("button.table"),
                tournament.mode(),
                Standings.of(tournament),
                hasMedals(tournament),
                List.of(List.of(back)));
    }

    public static Screen results(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        Button newTournament = new Button(texts.get("button.newTournament"), CallbackData.newTournament());
        return tableScreen(
                texts,
                texts.get("results.finished"),
                tournament.mode(),
                Standings.of(tournament),
                hasMedals(tournament),
                List.of(List.of(newTournament)));
    }

    public static Screen resultsCaption(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        String title = texts.get("results.captionTitle") + " ";
        String winner = Standings.of(tournament).get(0).player().name();
        Button newTournament = new Button(texts.get("button.newTournament"), CallbackData.newTournament());
        return new Screen(
                title + winner,
                List.of(List.of(newTournament)),
                false,
                List.of(new TextStyle(TextStyle.Kind.BOLD, title.length(), winner.length())));
    }

    public static Screen finished(Texts texts) {
        return new Screen(texts.get("results.finishedShort"), List.of(), false);
    }

    private static Screen tableScreen(Texts texts, String title, Mode mode, List<Standing> standings,
            boolean hasMedals, List<List<Button>> rows) {
        StringBuilder text = new StringBuilder(title).append("\n\n");
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, title.length()));
        for (int i = 0; i < standings.size(); i++) {
            if (i > 0) {
                text.append('\n');
            }
            Standing standing = standings.get(i);
            text.append(place(i, hasMedals)).append(' ');
            appendBold(text, styles, standing.player().name());
            text.append(" · ");
            if (mode == Mode.MEXICANO) {
                appendBold(text, styles, standing.averageText(texts.decimalSeparator()));
                if (standing.played() == 0) {
                    text.append(" (").append(texts.get("table.notPlayedYet")).append(')');
                } else {
                    text.append(" (")
                            .append(texts.get("table.stats", standing.points(), standing.played(),
                                    diffText(standing.diff())))
                            .append(')');
                }
            } else {
                appendBold(text, styles, String.valueOf(standing.points()));
                text.append(" (").append(diffText(standing.diff())).append(')');
            }
        }
        String note = mode == Mode.MEXICANO ? texts.get("table.noteMexicano") : texts.get("table.note");
        text.append("\n\n").append(note);
        return new Screen(text.toString(), rows, false, styles);
    }

    private static void appendBold(StringBuilder text, List<TextStyle> styles, String fragment) {
        styles.add(new TextStyle(TextStyle.Kind.BOLD, text.length(), fragment.length()));
        text.append(fragment);
    }

    private static String place(int index, boolean hasMedals) {
        if (hasMedals && index < MEDALS.length) {
            return MEDALS[index];
        }
        return (index + 1) + ".";
    }

    private static boolean hasMedals(Tournament tournament) {
        return hasFinishedRound(tournament);
    }

    private static boolean hasFinishedRound(Tournament tournament) {
        for (Round round : tournament.rounds()) {
            if (round.isComplete()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasFutureRound(Tournament tournament) {
        return tournament.mode() == Mode.AMERICANO
                && tournament.rounds().size() < tournament.schedule().size();
    }

    private static Round currentRound(Tournament tournament) {
        if (tournament.rounds().isEmpty()) {
            throw new IllegalArgumentException("tournament has no rounds");
        }
        return tournament.rounds().get(tournament.rounds().size() - 1);
    }

    private static Round round(Tournament tournament, int number) {
        for (Round candidate : tournament.rounds()) {
            if (candidate.number() == number) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("no round " + number);
    }

    private static Match match(Tournament tournament, int round, int court) {
        for (Round candidate : tournament.rounds()) {
            if (candidate.number() != round) {
                continue;
            }
            for (Match match : candidate.matches()) {
                if (match.court() == court) {
                    return match;
                }
            }
        }
        throw new IllegalArgumentException("no match on court " + court + " in round " + round);
    }

    private static String roundTitle(Texts texts, Tournament tournament, int number) {
        if (tournament.mode() == Mode.AMERICANO) {
            return texts.get("round.titleOf", number, tournament.schedule().size());
        }
        return texts.get("round.title", number);
    }

    private static String restingText(Round round) {
        List<String> names = new ArrayList<>(round.resting().size());
        for (Player player : round.resting()) {
            names.add(player.name());
        }
        return String.join(", ", names);
    }

    private static String scoreText(Texts texts, Match match) {
        if (match.score() == null) {
            return texts.get("round.scoreMissing");
        }
        return match.score().first() + ":" + match.score().second();
    }

    private static String pairText(Pair pair) {
        return pair.a().name() + " + " + pair.b().name();
    }

    private static String playerList(List<String> names) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                text.append('\n');
            }
            text.append(i + 1).append(". ").append(names.get(i));
        }
        return text.toString();
    }

    private static String diffText(int diff) {
        if (diff > 0) {
            return "+" + diff;
        }
        if (diff < 0) {
            return "−" + Math.abs(diff);
        }
        return "0";
    }

    private static List<List<Button>> rows(List<Button> buttons) {
        return rows(buttons, MAX_BUTTONS_IN_ROW);
    }

    private static List<List<Button>> rows(List<Button> buttons, int maxInRow) {
        List<List<Button>> rows = new ArrayList<>();
        for (int i = 0; i < buttons.size(); i += maxInRow) {
            rows.add(List.copyOf(buttons.subList(i, Math.min(i + maxInRow, buttons.size()))));
        }
        return List.copyOf(rows);
    }

    private static List<List<Button>> withBackRow(List<List<Button>> rows, Button back) {
        List<List<Button>> result = new ArrayList<>(rows);
        result.add(List.of(back));
        return List.copyOf(result);
    }
}
