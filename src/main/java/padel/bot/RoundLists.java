package padel.bot;

import padel.domain.Match;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Tournament;
import padel.i18n.Texts;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class RoundLists {
    public static final int MAX_PAGE_CHARS = 3500;
    public static final int MAX_PAGE_STYLES = 90;
    public static final int MAX_PAGE_ROUNDS = 8;
    private static final int HEADER_RESERVE = 40;
    private static final int HEADER_STYLE_RESERVE = 1;
    private static final String SEPARATOR = "\n\n";
    private static final int PICKS_IN_ROW = 4;

    public record Page(String text, List<TextStyle> styles, List<Integer> rounds) {
        public Page {
            Objects.requireNonNull(text, "text");
            styles = List.copyOf(Objects.requireNonNull(styles, "styles"));
            rounds = List.copyOf(Objects.requireNonNull(rounds, "rounds"));
        }
    }

    private RoundLists() {
    }

    public static List<Page> historyPages(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        boolean prefix = courtPrefix(tournament);
        List<Block> blocks = new ArrayList<>();
        for (Round round : tournament.rounds()) {
            if (round.isComplete()) {
                blocks.add(historyBlock(texts, round, prefix));
            }
        }
        return render(texts, texts.get("list.historyTitle"), blocks);
    }

    public static Screen historyScreen(Texts texts, List<Page> pages, int page) {
        Page current = page(pages, page);
        StringBuilder text = new StringBuilder(current.text())
                .append(SEPARATOR).append(texts.get("list.hintCorrect"));
        List<List<Button>> rows = new ArrayList<>();
        if (pages.size() > 1) {
            List<Button> nav = new ArrayList<>();
            if (page > 1) {
                nav.add(new Button(texts.get("button.prev"), CallbackData.history(page - 1)));
            }
            if (page < pages.size()) {
                nav.add(new Button(texts.get("button.nextPage"), CallbackData.history(page + 1)));
            }
            rows.add(List.copyOf(nav));
        }
        List<Button> edits = new ArrayList<>();
        for (int number : current.rounds()) {
            edits.add(new Button(texts.get("button.editRound", number), CallbackData.correct(number)));
        }
        rows.addAll(rows(edits, PICKS_IN_ROW));
        rows.add(List.of(new Button(texts.get("button.backRound"), CallbackData.back())));
        return new Screen(text.toString(), List.copyOf(rows), false, current.styles());
    }

    public static int pageOf(List<Page> pages, int round) {
        Objects.requireNonNull(pages, "pages");
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).rounds().contains(round)) {
                return i + 1;
            }
        }
        return 1;
    }

    public static List<Screen> historyMessages(List<Page> pages) {
        Objects.requireNonNull(pages, "pages");
        List<Screen> messages = new ArrayList<>();
        for (Page page : pages) {
            messages.add(new Screen(page.text(), List.of(), false, page.styles()));
        }
        return List.copyOf(messages);
    }

    public static List<Page> futurePages(Texts texts, Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        boolean prefix = courtPrefix(tournament);
        List<Block> blocks = new ArrayList<>();
        List<Round> schedule = tournament.schedule();
        for (int i = tournament.rounds().size(); i < schedule.size(); i++) {
            blocks.add(futureBlock(texts, schedule.get(i), prefix));
        }
        return render(texts, texts.get("list.futureTitle"), blocks);
    }

    public static Screen futureScreen(Texts texts, Tournament tournament, List<Page> pages, int page) {
        Objects.requireNonNull(tournament, "tournament");
        Page current = page(pages, page);
        Round currentRound = currentRound(tournament);
        StringBuilder text = new StringBuilder(current.text());
        boolean resting = hasResting(tournament);
        boolean complete = currentRound.isComplete();
        boolean partial = !complete && hasScore(currentRound);
        if (resting) {
            String hint = partial ? texts.get("list.hintPartial")
                    : complete ? texts.get("list.hintNext") : texts.get("list.hintReplace");
            text.append(SEPARATOR).append(hint);
        }
        List<List<Button>> rows = new ArrayList<>();
        if (resting && !partial) {
            List<Button> picks = new ArrayList<>();
            for (int number : current.rounds()) {
                Round chosen = tournament.schedule().get(number - 1);
                picks.add(new Button(
                        texts.get("button.pickRound", number),
                        CallbackData.pick(currentRound.number(), number, control(chosen))));
            }
            rows.addAll(rows(picks, PICKS_IN_ROW));
        }
        if (pages.size() > 1) {
            List<Button> nav = new ArrayList<>();
            if (page > 1) {
                nav.add(new Button(texts.get("button.prev"), CallbackData.future(page - 1)));
            }
            if (page < pages.size()) {
                nav.add(new Button(texts.get("button.nextPage"), CallbackData.future(page + 1)));
            }
            rows.add(List.copyOf(nav));
        }
        rows.add(List.of(new Button(texts.get("button.backRound"), CallbackData.back())));
        return new Screen(text.toString(), List.copyOf(rows), false, current.styles());
    }

    public static boolean hasResting(Tournament tournament) {
        Objects.requireNonNull(tournament, "tournament");
        for (Round round : tournament.schedule()) {
            if (!round.resting().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static int control(Round round) {
        Objects.requireNonNull(round, "round");
        int hash = 17;
        for (Match match : round.matches()) {
            hash = 31 * hash + match.court();
            hash = 31 * hash + match.first().a().id();
            hash = 31 * hash + match.first().b().id();
            hash = 31 * hash + match.second().a().id();
            hash = 31 * hash + match.second().b().id();
        }
        for (Player player : round.resting()) {
            hash = 31 * hash + player.id();
        }
        return hash & Integer.MAX_VALUE;
    }

    private static boolean courtPrefix(Tournament tournament) {
        int occupied = Math.min(tournament.courts(), tournament.players().size() / 4);
        return occupied > 1;
    }

    private static Block futureBlock(Texts texts, Round round, boolean prefix) {
        StringBuilder text = new StringBuilder(texts.get("round.title", round.number()));
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, text.length()));
        for (Match match : round.matches()) {
            text.append('\n');
            if (prefix) {
                text.append(texts.get("court.label", match.court())).append(": ");
            }
            text.append(pairText(match.first())).append(" — ").append(pairText(match.second()));
        }
        if (!round.resting().isEmpty()) {
            text.append('\n').append(texts.get("round.resting", restingText(round)));
        }
        return new Block(text.toString(), styles, round.number());
    }

    private static Round currentRound(Tournament tournament) {
        if (tournament.rounds().isEmpty()) {
            throw new IllegalArgumentException("tournament has no rounds");
        }
        return tournament.rounds().get(tournament.rounds().size() - 1);
    }

    private static boolean hasScore(Round round) {
        for (Match match : round.matches()) {
            if (match.score() != null) {
                return true;
            }
        }
        return false;
    }

    private static List<List<Button>> rows(List<Button> buttons, int maxInRow) {
        List<List<Button>> rows = new ArrayList<>();
        for (int i = 0; i < buttons.size(); i += maxInRow) {
            rows.add(List.copyOf(buttons.subList(i, Math.min(i + maxInRow, buttons.size()))));
        }
        return rows;
    }

    private static Block historyBlock(Texts texts, Round round, boolean prefix) {
        StringBuilder text = new StringBuilder(texts.get("round.title", round.number()));
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, text.length()));
        for (Match match : round.matches()) {
            text.append('\n');
            if (prefix) {
                text.append(texts.get("court.label", match.court())).append(": ");
            }
            text.append(pairText(match.first())).append(" — ").append(pairText(match.second()))
                    .append(", ");
            int scoreStart = text.length();
            text.append(match.score().first()).append(':').append(match.score().second());
            styles.add(new TextStyle(TextStyle.Kind.BOLD, scoreStart, text.length() - scoreStart));
        }
        return new Block(text.toString(), styles, round.number());
    }

    private static String restingText(Round round) {
        List<String> names = new ArrayList<>(round.resting().size());
        for (Player player : round.resting()) {
            names.add(player.name());
        }
        return String.join(", ", names);
    }

    private static String pairText(Pair pair) {
        return pair.a().name() + " + " + pair.b().name();
    }

    private record Block(String text, List<TextStyle> styles, int number) {
    }

    private static List<Page> render(Texts texts, String title, List<Block> blocks) {
        List<List<Block>> pages = paginate(blocks);
        List<Page> result = new ArrayList<>();
        int total = pages.size();
        for (int i = 0; i < total; i++) {
            result.add(renderPage(texts, title, i + 1, total, pages.get(i)));
        }
        return List.copyOf(result);
    }

    private static Page renderPage(Texts texts, String title, int page, int total, List<Block> blocks) {
        String header = total > 1 ? title + " " + texts.get("list.pageOf", page, total) : title;
        StringBuilder text = new StringBuilder(header).append(SEPARATOR);
        List<TextStyle> styles = new ArrayList<>();
        styles.add(new TextStyle(TextStyle.Kind.BOLD, 0, header.length()));
        List<Integer> numbers = new ArrayList<>(blocks.size());
        for (int i = 0; i < blocks.size(); i++) {
            if (i > 0) {
                text.append(SEPARATOR);
            }
            Block block = blocks.get(i);
            int base = text.length();
            text.append(block.text());
            for (TextStyle style : block.styles()) {
                styles.add(new TextStyle(style.kind(), base + style.offset(), style.length()));
            }
            numbers.add(block.number());
        }
        return new Page(text.toString(), styles, numbers);
    }

    private static List<List<Block>> paginate(List<Block> blocks) {
        List<List<Block>> pages = new ArrayList<>();
        List<Block> current = new ArrayList<>();
        int chars = 0;
        int styles = 0;
        for (Block block : blocks) {
            int addChars = block.text().length() + (current.isEmpty() ? 0 : SEPARATOR.length());
            int addStyles = block.styles().size();
            boolean overflow = !current.isEmpty()
                    && (current.size() >= MAX_PAGE_ROUNDS
                            || chars + addChars > MAX_PAGE_CHARS - HEADER_RESERVE
                            || styles + addStyles > MAX_PAGE_STYLES - HEADER_STYLE_RESERVE);
            if (overflow) {
                pages.add(List.copyOf(current));
                current = new ArrayList<>();
                chars = 0;
                styles = 0;
                addChars = block.text().length();
            }
            current.add(block);
            chars += addChars;
            styles += addStyles;
        }
        if (!current.isEmpty()) {
            pages.add(List.copyOf(current));
        }
        return pages;
    }

    private static Page page(List<Page> pages, int page) {
        Objects.requireNonNull(pages, "pages");
        if (page < 1 || page > pages.size()) {
            throw new IllegalArgumentException("page must be in [1, " + pages.size() + "]: " + page);
        }
        return pages.get(page - 1);
    }

}
