package padel.card;

import padel.domain.Mode;
import padel.domain.Round;
import padel.domain.Standing;
import padel.domain.Standings;
import padel.domain.Tournament;
import padel.i18n.Texts;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

public final class ResultsCard {
    static final int WIDTH = 1080;

    static final int TOP = 640;

    static final int PADDING = 48;

    static final int ROW = 84;

    static final int FOOTER = 100;

    static final int NAME_GAP = 110;

    private static final int HEADER_ROWS = 64;
    static final int BALL_SIZE = 84;
    private static final int COLUMN_GAP = 20;
    private static final int PODIUM_INNER = 32;
    static final int PLAYER_TEXT_X = PADDING + 96;
    private static final int PODIUM_NAME_SIZE = 32;
    private static final int MIN_NAME_SIZE = 24;
    private static final int TABLE_NAME_SIZE = 33;
    private static final String ELLIPSIS = "…";

    private static final int[] PODIUM_ORDER = {1, 0, 2};

    private static final int[] PODIUM_HEIGHTS = {300, 370, 260};

    private static final Color BG = new Color(0x0E1B2C);
    private static final Color CARD = new Color(0x16283D);
    private static final Color ALT = new Color(0x1B3049);
    private static final Color TEXT = new Color(0xF3F7FB);
    private static final Color MUTED = new Color(0x8FA5BC);
    private static final Color LIME = new Color(0xD4F23C);
    private static final Color GREEN = new Color(0x4ADE80);
    private static final Color RED = new Color(0xFB7185);

    private static final Color[] MEDALS = {
        new Color(0xF6C945),
        new Color(0xC3CEDA),
        new Color(0xD8935A)
    };

    private static final Font REGULAR = loadFont("/fonts/LiberationSans-Regular.ttf");
    private static final Font BOLD = loadFont("/fonts/LiberationSans-Bold.ttf");

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private ResultsCard() {
    }

    public static byte[] png(Tournament tournament, LocalDate date, Texts texts) {
        Objects.requireNonNull(tournament, "tournament");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(texts, "texts");
        int finished = finishedRounds(tournament);
        if (finished == 0) {
            throw new IllegalArgumentException("tournament has no finished rounds");
        }
        List<Standing> rows = Standings.of(tournament);
        int height = TOP + HEADER_ROWS + ROW * rows.size() + FOOTER;

        BufferedImage image = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            applyHints(g);
            g.setColor(BG);
            g.fillRect(0, 0, WIDTH, height);
            drawHeader(g, texts, subtitle(tournament, finished, date, texts));
            drawPodium(g, texts, rows, tournament.mode());
            drawTable(g, texts, rows, tournament.mode());
        } finally {
            g.dispose();
        }
        return toPng(image);
    }

    static String subtitle(Tournament tournament, LocalDate date, Texts texts) {
        return subtitle(tournament, finishedRounds(tournament), date, texts);
    }

    static String plural(int n, String one, String few, String many) {
        return Texts.pluralForms(n, one, few, many);
    }

    static String diffText(int diff) {
        if (diff > 0) {
            return "+" + diff;
        }
        if (diff < 0) {
            return "−" + (-diff);
        }
        return "0";
    }

    static String podiumValue(Standing row, Mode mode, Texts texts) {
        return mode == Mode.MEXICANO ? row.averageText(texts.decimalSeparator()) : String.valueOf(row.points());
    }

    static String podiumCaption(Standing row, Mode mode, Texts texts) {
        if (mode == Mode.MEXICANO) {
            return texts.get("card.pointsPerMatch");
        }
        return texts.plural("points.count", row.points());
    }

    static String pointsHeader(Mode mode, Texts texts) {
        return mode == Mode.MEXICANO ? texts.get("card.pointsHeaderMatch") : texts.get("card.pointsHeader");
    }

    static String footer(Mode mode, Texts texts) {
        if (mode == Mode.MEXICANO) {
            return texts.get("card.footerMexicano");
        }
        return texts.get("card.footer");
    }

    static Font font(boolean bold, float size) {
        return (bold ? BOLD : REGULAR).deriveFont(size);
    }

    static int textWidth(Graphics2D g, String text) {
        return g.getFontMetrics().stringWidth(text);
    }

    static String fit(Graphics2D g, String text, int maxWidth) {
        if (textWidth(g, text) <= maxWidth) {
            return text;
        }
        String shortened = text;
        while (!shortened.isEmpty() && textWidth(g, shortened + ELLIPSIS) > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened.strip() + ELLIPSIS;
    }

    static Font nameFont(Graphics2D g, String name, boolean bold, int startSize, int maxWidth) {
        int size = startSize;
        g.setFont(font(bold, size));
        while (textWidth(g, name) > maxWidth && size > MIN_NAME_SIZE) {
            size--;
            g.setFont(font(bold, size));
        }
        return g.getFont();
    }

    static int podiumCenterX(int rank) {
        int column = columnOf(rank);
        return PADDING + column * (podiumColumnWidth() + COLUMN_GAP) + podiumColumnWidth() / 2;
    }

    static int podiumCenterY(int rank) {
        int column = columnOf(rank);
        int top = TOP - 30 - PODIUM_HEIGHTS[column];
        return top + 36 + podiumRadius(rank);
    }

    static int podiumRadius(int rank) {
        return rank == 0 ? 42 : 36;
    }

    static int tableNameMax() {
        return diffColumnX() - NAME_GAP - PLAYER_TEXT_X;
    }

    static int podiumNameMax() {
        return podiumColumnWidth() - PODIUM_INNER;
    }

    static int diffColumnX() {
        return WIDTH - PADDING - 330;
    }

    private static int podiumColumnWidth() {
        return (WIDTH - 2 * PADDING - 2 * COLUMN_GAP) / 3;
    }

    private static int columnOf(int rank) {
        int column = 0;
        while (PODIUM_ORDER[column] != rank) {
            column++;
        }
        return column;
    }

    private static String subtitle(Tournament tournament, int finished, LocalDate date, Texts texts) {
        String mode = tournament.mode() == Mode.AMERICANO
                ? texts.get("mode.americano")
                : texts.get("mode.mexicano");
        int players = tournament.players().size();
        return mode
                + "  ·  " + players + " " + texts.plural("players.count", players)
                + "  ·  " + finished + " " + texts.plural("rounds.count", finished)
                + "  ·  " + DATE_FORMAT.format(date);
    }

    private static int finishedRounds(Tournament tournament) {
        int finished = 0;
        for (Round round : tournament.rounds()) {
            if (round.isComplete()) {
                finished++;
            }
        }
        return finished;
    }

    private static void applyHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private static void drawHeader(Graphics2D g, Texts texts, String subtitle) {
        drawBall(g);
        g.setColor(TEXT);
        g.setFont(font(true, 56));
        g.drawString(texts.get("card.title"), PADDING, 98);
        g.setColor(MUTED);
        g.setFont(font(false, 30));
        g.drawString(subtitle, PADDING, 146);
    }

    private static void drawBall(Graphics2D g) {
        int x = WIDTH - PADDING - BALL_SIZE;
        Ellipse2D ball = new Ellipse2D.Float(x, 48, BALL_SIZE, BALL_SIZE);
        g.setColor(LIME);
        g.fill(ball);
        Shape previous = g.getClip();
        g.clip(ball);
        g.setColor(BG);
        g.setStroke(new BasicStroke(5));
        g.draw(new Ellipse2D.Float(x - 52, 40, BALL_SIZE, 100));
        g.draw(new Ellipse2D.Float(x + 52, 40, BALL_SIZE, 100));
        g.setClip(previous);
    }

    private static void drawPodium(Graphics2D g, Texts texts, List<Standing> rows, Mode mode) {
        int columnWidth = podiumColumnWidth();
        int base = TOP - 30;
        for (int column = 0; column < PODIUM_ORDER.length; column++) {
            int rank = PODIUM_ORDER[column];
            Standing row = rows.get(rank);
            int x = PADDING + column * (columnWidth + COLUMN_GAP);
            int y = base - PODIUM_HEIGHTS[column];
            roundRect(g, CARD, x, y, columnWidth, PODIUM_HEIGHTS[column], 36);
            roundRect(g, MEDALS[rank], x, y, columnWidth, 10, 10);
            drawMedal(g, texts, rank, x + columnWidth / 2, y, columnWidth, row, mode);
        }
    }

    private static void drawMedal(Graphics2D g, Texts texts, int rank, int centerX, int top, int columnWidth,
            Standing row, Mode mode) {
        int radius = podiumRadius(rank);
        int centerY = top + 36 + radius;
        g.setColor(MEDALS[rank]);
        g.fill(new Ellipse2D.Float(centerX - radius, centerY - radius, 2 * radius, 2 * radius));
        g.setColor(BG);
        g.setFont(font(true, rank == 0 ? 48 : 40));
        drawCentered(g, String.valueOf(rank + 1), centerX, centerY + (rank == 0 ? 17 : 14));

        String name = row.player().name();
        int nameMax = columnWidth - PODIUM_INNER;
        nameFont(g, name, true, PODIUM_NAME_SIZE, nameMax);
        g.setColor(TEXT);
        drawCentered(g, fit(g, name, nameMax), centerX, centerY + radius + 46);

        g.setColor(MEDALS[rank]);
        g.setFont(font(true, rank == 0 ? 84 : 62));
        drawCentered(g, podiumValue(row, mode, texts), centerX, centerY + radius + (rank == 0 ? 134 : 112));
        if (rank == 0) {
            g.setColor(MUTED);
            g.setFont(font(false, 26));
            drawCentered(g, podiumCaption(row, mode, texts), centerX, centerY + radius + 172);
        }
    }

    private static void drawTable(Graphics2D g, Texts texts, List<Standing> rows, Mode mode) {
        int diffX = diffColumnX();
        int winsX = WIDTH - PADDING - 170;
        int pointsX = WIDTH - PADDING - 32;
        int y = TOP;
        g.setColor(MUTED);
        g.setFont(font(false, 26));
        g.drawString(texts.get("card.headerPlayer"), PLAYER_TEXT_X, y + 40);
        drawRight(g, texts.get("card.headerBalls"), diffX, y + 40);
        drawRight(g, texts.get("card.headerWins"), winsX, y + 40);
        drawRight(g, pointsHeader(mode, texts), pointsX, y + 40);
        y += HEADER_ROWS;

        for (int i = 0; i < rows.size(); i++) {
            Standing row = rows.get(i);
            roundRect(g, i % 2 == 0 ? CARD : ALT, PADDING, y + 3, WIDTH - 2 * PADDING, ROW - 6, 22);
            int baseline = y + ROW / 2 + 12;
            drawPlace(g, i, y, baseline);

            String name = row.player().name();
            g.setColor(TEXT);
            nameFont(g, name, i < 3, TABLE_NAME_SIZE, tableNameMax());
            g.drawString(fit(g, name, tableNameMax()), PLAYER_TEXT_X, baseline);

            g.setColor(row.diff() > 0 ? GREEN : row.diff() < 0 ? RED : MUTED);
            g.setFont(font(false, TABLE_NAME_SIZE));
            drawRight(g, diffText(row.diff()), diffX, baseline);

            g.setColor(MUTED);
            drawRight(g, texts.get("card.winsOf", row.wins(), row.played()), winsX, baseline);

            g.setColor(TEXT);
            g.setFont(font(true, 40));
            drawRight(g, podiumValue(row, mode, texts), pointsX, baseline + 2);
            y += ROW;
        }

        g.setColor(MUTED);
        g.setFont(font(false, 24));
        drawCentered(g, footer(mode, texts), WIDTH / 2, y + 54);
    }

    private static void drawPlace(Graphics2D g, int index, int rowTop, int baseline) {
        if (index < 3) {
            g.setColor(MEDALS[index]);
            g.fill(new Ellipse2D.Float(PADDING + 22, rowTop + ROW / 2 - 23, 46, 46));
            g.setColor(BG);
        } else {
            g.setColor(MUTED);
        }
        g.setFont(font(true, 28));
        drawCentered(g, String.valueOf(index + 1), PADDING + 45, baseline - 2);
    }

    private static void roundRect(Graphics2D g, Color color, int x, int y, int width, int height, int radius) {
        g.setColor(color);
        g.fill(new RoundRectangle2D.Float(x, y, width, height, radius, radius));
    }

    private static void drawRight(Graphics2D g, String text, int x, int y) {
        g.drawString(text, x - textWidth(g, text), y);
    }

    private static void drawCentered(Graphics2D g, String text, int x, int y) {
        g.drawString(text, x - textWidth(g, text) / 2, y);
    }

    private static byte[] toPng(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot encode results card", e);
        }
    }

    private static Font loadFont(String path) {
        try (InputStream in = ResultsCard.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("font resource is missing: " + path);
            }
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (FontFormatException e) {
            throw new IllegalStateException("font is broken: " + path, e);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot load font " + path, e);
        }
    }
}
