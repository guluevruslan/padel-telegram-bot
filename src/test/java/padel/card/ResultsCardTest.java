package padel.card;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.Scoring;
import padel.domain.ScoringType;
import padel.domain.Standing;
import padel.domain.Standings;
import padel.domain.Tournament;
import padel.i18n.Language;
import padel.i18n.Texts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResultsCardTest {
    private static final Texts TEXTS = Texts.of(Language.RU);

    private static final LocalDate DATE = LocalDate.of(2026, 12, 19);

    private static final Color GOLD = new Color(0xF6C945);
    private static final Color SILVER = new Color(0xC3CEDA);
    private static final Color BRONZE = new Color(0xD8935A);
    private static final Color GREEN = new Color(0x4ADE80);
    private static final Color RED = new Color(0xFB7185);
    private static final Color MUTED = new Color(0x8FA5BC);
    private static final Color LIME = new Color(0xD4F23C);
    private static final Color BG = new Color(0x0E1B2C);
    private static final Color CARD = new Color(0x16283D);
    private static final Color ALT = new Color(0x1B3049);

    @Test
    void subtitleShowsModePlayersFinishedRoundsAndDate() {
        List<Player> players = players("Александр", "Константин Петров", "Анна", "Борис",
                "Екатерина Соколова", "Иван", "Вера", "Миша");
        List<Round> rounds = new ArrayList<>();
        for (int number = 1; number <= 7; number++) {
            rounds.add(round(number,
                    match(players.get(0), players.get(1), players.get(2), players.get(3), 21, 15),
                    match(players.get(4), players.get(5), players.get(6), players.get(7), 19, 21)));
        }
        rounds.add(round(8, List.of(),
                match(players.get(0), players.get(1), players.get(2), players.get(3), null, null)));
        Tournament tournament = tournament(Mode.AMERICANO, players, rounds);

        assertThat(ResultsCard.subtitle(tournament, DATE, TEXTS))
                .isEqualTo("Американо  ·  8 игроков  ·  7 раундов  ·  19.12.2026");
    }

    @Test
    void subtitleUsesSingularFormsAndMexicanoMode() {
        List<Player> players = players("Анна", "Борис", "Вера", "Глеб");
        Tournament tournament = tournament(Mode.MEXICANO, players,
                List.of(round(1, match(players.get(0), players.get(1), players.get(2), players.get(3), 21, 15))));

        assertThat(ResultsCard.subtitle(tournament, DATE, TEXTS))
                .isEqualTo("Мексикано  ·  4 игрока  ·  1 раунд  ·  19.12.2026");
    }

    @Test
    void roundsDeclineCorrectly() {
        assertThat(rounds(1)).isEqualTo("1 раунд");
        assertThat(rounds(2)).isEqualTo("2 раунда");
        assertThat(rounds(5)).isEqualTo("5 раундов");
        assertThat(rounds(11)).isEqualTo("11 раундов");
        assertThat(rounds(12)).isEqualTo("12 раундов");
        assertThat(rounds(14)).isEqualTo("14 раундов");
        assertThat(rounds(21)).isEqualTo("21 раунд");
        assertThat(rounds(22)).isEqualTo("22 раунда");
        assertThat(rounds(111)).isEqualTo("111 раундов");
        assertThat(rounds(112)).isEqualTo("112 раундов");
        assertThat(rounds(122)).isEqualTo("122 раунда");
    }

    @Test
    void playersAndPointsDeclineCorrectly() {
        assertThat(ResultsCard.plural(4, "игрок", "игрока", "игроков")).isEqualTo("игрока");
        assertThat(ResultsCard.plural(5, "игрок", "игрока", "игроков")).isEqualTo("игроков");
        assertThat(ResultsCard.plural(21, "игрок", "игрока", "игроков")).isEqualTo("игрок");

        assertThat(ResultsCard.plural(81, "очко", "очка", "очков")).isEqualTo("очко");
        assertThat(ResultsCard.plural(82, "очко", "очка", "очков")).isEqualTo("очка");
        assertThat(ResultsCard.plural(88, "очко", "очка", "очков")).isEqualTo("очков");
    }

    @Test
    void diffTextUsesPlusMinusAndZero() {
        assertThat(ResultsCard.diffText(12)).isEqualTo("+12");
        assertThat(ResultsCard.diffText(-5)).isEqualTo("−5");
        assertThat(ResultsCard.diffText(0)).isEqualTo("0");
    }

    @Test
    void pngHasExpectedSizeForFourEightAndSixteenPlayers() throws IOException {
        File directory = new File("build/cards");
        assertThat(directory.mkdirs() || directory.isDirectory()).isTrue();

        for (int players : new int[] {4, 8, 16}) {
            BufferedImage image = read(ResultsCard.png(example(players), DATE, TEXTS));

            assertThat(image.getWidth()).isEqualTo(1080);
            assertThat(image.getHeight()).isEqualTo(640 + 64 + 84 * players + 100);

            File file = new File(directory, players + ".png");
            ImageIO.write(image, "png", file);
            assertThat(file).exists();
        }
    }

    @Test
    void podiumCirclesAreGoldSilverAndBronze() {
        BufferedImage image = read(ResultsCard.png(example(8), DATE, TEXTS));

        assertThat(pixelAt(image, ResultsCard.podiumCenterX(0),
                ResultsCard.podiumCenterY(0) - ResultsCard.podiumRadius(0) + 8)).isEqualTo(GOLD);
        assertThat(pixelAt(image, ResultsCard.podiumCenterX(1),
                ResultsCard.podiumCenterY(1) - ResultsCard.podiumRadius(1) + 8)).isEqualTo(SILVER);
        assertThat(pixelAt(image, ResultsCard.podiumCenterX(2),
                ResultsCard.podiumCenterY(2) - ResultsCard.podiumRadius(2) + 8)).isEqualTo(BRONZE);
    }

    @Test
    void ballIsLimeAndRowsAlternateColors() {
        BufferedImage image = read(ResultsCard.png(example(8), DATE, TEXTS));

        int lime = 0;
        for (int y = 45; y < 135; y++) {
            for (int x = 940; x < 1040; x++) {
                if (pixelAt(image, x, y).equals(LIME)) {
                    lime++;
                }
            }
        }
        assertThat(lime).isGreaterThan(500);

        assertThat(pixelAt(image, 10, 300)).isEqualTo(BG);
        assertThat(pixelAt(image, 600, 740)).isEqualTo(CARD);
        assertThat(pixelAt(image, 600, 824)).isEqualTo(ALT);
    }

    @Test
    void diffColumnIsGreenRedAndGray() {
        List<Player> players = players("Анна", "Борис", "Вера", "Глеб", "Олег");
        Round round = new Round(1,
                List.of(match(players.get(0), players.get(1), players.get(2), players.get(3), 21, 15)),
                List.of(players.get(4)));
        Tournament tournament = tournament(Mode.AMERICANO, players, List.of(round));
        BufferedImage image = read(ResultsCard.png(tournament, DATE, TEXTS));

        assertThat(countNear(image, 0, GREEN)).isPositive();
        assertThat(countNear(image, 0, RED)).isZero();
        assertThat(countNear(image, 0, MUTED)).isZero();

        assertThat(countNear(image, 2, RED)).isPositive();
        assertThat(countNear(image, 2, GREEN)).isZero();
        assertThat(countNear(image, 2, MUTED)).isZero();

        assertThat(countNear(image, 4, MUTED)).isPositive();
        assertThat(countNear(image, 4, GREEN)).isZero();
        assertThat(countNear(image, 4, RED)).isZero();
    }

    @Test
    void tableNameFontShrinksBeforeCut() {
        Graphics2D g = scratch();
        try {
            Font shortFont = ResultsCard.nameFont(g, "Анна", true, 33, ResultsCard.tableNameMax());
            assertThat(shortFont.getSize()).isEqualTo(33);

            String medium = "Ширококрылова Александра";
            Font mediumFont = ResultsCard.nameFont(g, medium, true, 33, ResultsCard.tableNameMax());
            assertThat(mediumFont.getSize()).isBetween(24, 32);
            g.setFont(mediumFont);
            assertThat(ResultsCard.textWidth(g, medium)).isLessThanOrEqualTo(ResultsCard.tableNameMax());
            assertThat(ResultsCard.fit(g, medium, ResultsCard.tableNameMax())).isEqualTo(medium);

            String huge = "Щ".repeat(30);
            Font hugeFont = ResultsCard.nameFont(g, huge, true, 33, ResultsCard.tableNameMax());
            assertThat(hugeFont.getSize()).isEqualTo(24);
            g.setFont(hugeFont);
            assertThat(ResultsCard.textWidth(g, huge)).isGreaterThan(ResultsCard.tableNameMax());
            String cut = ResultsCard.fit(g, huge, ResultsCard.tableNameMax());
            assertThat(cut).endsWith("…");
            assertThat(ResultsCard.textWidth(g, cut)).isLessThanOrEqualTo(ResultsCard.tableNameMax());
        } finally {
            g.dispose();
        }
    }

    @Test
    void thirtyCharacterNamesAreCutBeforeTheNextColumn() {
        Tournament tournament = example(16);
        for (Player player : tournament.players()) {
            assertThat(player.name()).hasSize(30);
        }
        BufferedImage image = read(ResultsCard.png(tournament, DATE, TEXTS));
        String name = tournament.players().get(0).name();

        Graphics2D g = scratch();
        try {
            g.setFont(ResultsCard.font(true, 33));
            assertThat(ResultsCard.textWidth(g, name)).isGreaterThan(ResultsCard.tableNameMax());
            String cut = ResultsCard.fit(g, name, ResultsCard.tableNameMax());
            assertThat(ResultsCard.textWidth(g, cut)).isLessThanOrEqualTo(ResultsCard.tableNameMax());
            assertThat(cut).endsWith("…");

            g.setFont(ResultsCard.font(true, 24));
            assertThat(ResultsCard.textWidth(g, name)).isGreaterThan(ResultsCard.podiumNameMax());
            String cutOnPodium = ResultsCard.fit(g, name, ResultsCard.podiumNameMax());
            assertThat(ResultsCard.textWidth(g, cutOnPodium)).isLessThanOrEqualTo(ResultsCard.podiumNameMax());
            assertThat(cutOnPodium).endsWith("…");
        } finally {
            g.dispose();
        }

        assertThat(ResultsCard.PLAYER_TEXT_X + ResultsCard.tableNameMax())
                .isLessThan(ResultsCard.diffColumnX());
        int from = ResultsCard.PLAYER_TEXT_X + ResultsCard.tableNameMax() + 3;
        int to = ResultsCard.diffColumnX() - 90;
        for (int row = 0; row < 16; row++) {
            int top = 640 + 64 + row * 84;
            assertThat(lightPixels(image, from, to, top, top + 84))
                    .as("light name pixels in row %s", row)
                    .isZero();
        }
    }

    @Test
    void mexicanoPodiumShowsAverageAndPointsPerMatchCaption() {
        Standing row = new Standing(new Player(0, "Анна"), 56, 2, 0, 4, 0);

        assertThat(ResultsCard.podiumValue(row, Mode.MEXICANO, TEXTS)).isEqualTo("14,0");
        assertThat(ResultsCard.podiumCaption(row, Mode.MEXICANO, TEXTS)).isEqualTo("очков за матч");

        assertThat(ResultsCard.podiumValue(row, Mode.AMERICANO, TEXTS)).isEqualTo("56");
        assertThat(ResultsCard.podiumCaption(row, Mode.AMERICANO, TEXTS)).isEqualTo("очков");
        assertThat(ResultsCard.podiumCaption(new Standing(new Player(1, "Борис"), 82, 2, 0, 4, 0),
                Mode.AMERICANO, TEXTS)).isEqualTo("очка");
    }

    @Test
    void mexicanoTableHeaderAndFooterExplainPlacesByAverage() {
        assertThat(ResultsCard.pointsHeader(Mode.MEXICANO, TEXTS)).isEqualTo("За матч");
        assertThat(ResultsCard.pointsHeader(Mode.AMERICANO, TEXTS)).isEqualTo("Очки");
        assertThat(ResultsCard.footer(Mode.MEXICANO, TEXTS))
                .isEqualTo("Места — по средним очкам за матч  ·  Мячи — забитые минус пропущенные");
        assertThat(ResultsCard.footer(Mode.AMERICANO, TEXTS))
                .isEqualTo("Мячи — забитые минус пропущенные");
    }

    @Test
    void mexicanoColumnHeaderAndFooterStayInsideTheirNeighbours() {
        Graphics2D g = scratch();
        try {
            int pointsX = ResultsCard.WIDTH - ResultsCard.PADDING - 32;
            int winsX = ResultsCard.WIDTH - ResultsCard.PADDING - 170;

            g.setFont(ResultsCard.font(false, 26));
            String header = ResultsCard.pointsHeader(Mode.MEXICANO, TEXTS);
            int headerLeft = pointsX - ResultsCard.textWidth(g, header);
            assertThat(headerLeft).as("left edge of wins-per-match header").isGreaterThan(winsX);
            assertThat(pointsX).as("right edge of wins-per-match header")
                    .isLessThanOrEqualTo(ResultsCard.WIDTH - ResultsCard.PADDING);

            g.setFont(ResultsCard.font(true, 40));
            String value = new Standing(new Player(0, "Анна"), 56, 2, 0, 4, 0).averageText(TEXTS.decimalSeparator());
            assertThat(pointsX - ResultsCard.textWidth(g, value))
                    .as("left edge of average %s", value).isGreaterThan(winsX);

            g.setFont(ResultsCard.font(false, 24));
            String footer = ResultsCard.footer(Mode.MEXICANO, TEXTS);
            int width = ResultsCard.textWidth(g, footer);
            int left = ResultsCard.WIDTH / 2 - width / 2;
            assertThat(left).as("left edge of caption").isGreaterThanOrEqualTo(ResultsCard.PADDING);
            assertThat(left + width).as("right edge of caption")
                    .isLessThanOrEqualTo(ResultsCard.WIDTH - ResultsCard.PADDING);

            Standing row = new Standing(new Player(0, "Анна"), 56, 2, 0, 4, 0);
            g.setFont(ResultsCard.font(false, 26));
            assertThat(ResultsCard.textWidth(g, ResultsCard.podiumCaption(row, Mode.MEXICANO, TEXTS)))
                    .as("caption under gold").isLessThanOrEqualTo(ResultsCard.podiumNameMax());
            g.setFont(ResultsCard.font(true, 84));
            assertThat(ResultsCard.textWidth(g, ResultsCard.podiumValue(row, Mode.MEXICANO, TEXTS)))
                    .as("average on podium").isLessThanOrEqualTo(ResultsCard.podiumNameMax());
        } finally {
            g.dispose();
        }
    }

    @Test
    void averageOnCardIsDotInEnglishAndCommaInSpanish() throws IOException {
        Standing row = new Standing(new Player(0, "Анна"), 56, 2, 0, 4, 0);
        Texts en = Texts.of(Language.EN);
        Texts es = Texts.of(Language.ES);

        assertThat(ResultsCard.podiumValue(row, Mode.MEXICANO, en)).isEqualTo("14.0");
        assertThat(ResultsCard.podiumValue(row, Mode.MEXICANO, es)).isEqualTo("14,0");
        assertThat(ResultsCard.podiumValue(row, Mode.AMERICANO, en)).isEqualTo("56");

        assertThat(read(ResultsCard.png(mexicanoExample(), DATE, en)).getWidth()).isEqualTo(1080);
        assertThat(read(ResultsCard.png(mexicanoExample(), DATE, es)).getWidth()).isEqualTo(1080);
        assertThat(ResultsCard.subtitle(mexicanoExample(), DATE, en))
                .isEqualTo("Mexicano  ·  5 players  ·  1 round  ·  19.12.2026");
        assertThat(ResultsCard.subtitle(mexicanoExample(), DATE, es))
                .isEqualTo("Mexicano  ·  5 jugadores  ·  1 ronda  ·  19.12.2026");
        assertThat(ResultsCard.footer(Mode.MEXICANO, en))
                .isEqualTo("Ranked by average points per match  ·  Diff: points won minus points lost");
        assertThat(ResultsCard.footer(Mode.MEXICANO, es))
                .isEqualTo("Orden: media de puntos por partido  ·  Dif.: puntos ganados menos perdidos");
    }

    @Test
    void englishAndSpanishHeadersFitOnSixteenPlayerCard() throws IOException {
        Tournament tournament = example(16);
        for (Language language : List.of(Language.EN, Language.ES)) {
            Texts texts = Texts.of(language);
            assertThat(read(ResultsCard.png(tournament, DATE, texts)).getHeight())
                    .as("%s", language)
                    .isEqualTo(640 + 64 + 84 * 16 + 100);

            Graphics2D g = scratch();
            try {
                int diffX = ResultsCard.diffColumnX();
                int winsX = ResultsCard.WIDTH - ResultsCard.PADDING - 170;
                int pointsX = ResultsCard.WIDTH - ResultsCard.PADDING - 32;
                int ballX = ResultsCard.WIDTH - ResultsCard.PADDING - ResultsCard.BALL_SIZE;

                g.setFont(ResultsCard.font(false, 30));
                int subtitleRight = ResultsCard.PADDING
                        + ResultsCard.textWidth(g, ResultsCard.subtitle(tournament, DATE, texts));
                assertThat(subtitleRight).as("%s subtitle", language)
                        .isLessThanOrEqualTo(ballX);

                g.setFont(ResultsCard.font(false, 26));
                int playerRight = ResultsCard.PLAYER_TEXT_X
                        + ResultsCard.textWidth(g, texts.get("card.headerPlayer"));
                int ballsLeft = diffX - ResultsCard.textWidth(g, texts.get("card.headerBalls"));
                int winsLeft = winsX - ResultsCard.textWidth(g, texts.get("card.headerWins"));
                int pointsLeft = pointsX
                        - ResultsCard.textWidth(g, ResultsCard.pointsHeader(Mode.MEXICANO, texts));
                int pointsRight = pointsX;

                assertThat(playerRight).as("%s player to balls", language).isLessThan(ballsLeft);
                assertThat(winsLeft).as("%s wins to balls", language).isGreaterThan(diffX);
                assertThat(pointsLeft).as("%s points to wins", language).isGreaterThan(winsX);
                assertThat(pointsRight).as("%s right edge", language)
                        .isLessThanOrEqualTo(ResultsCard.WIDTH - ResultsCard.PADDING);

                String winsCell = texts.get("card.winsOf", 10, 16);
                int winsCellLeft = winsX - ResultsCard.textWidth(g, winsCell);
                assertThat(winsCellLeft).as("%s wins in row", language).isGreaterThan(diffX);

                g.setFont(ResultsCard.font(false, 24));
                String footer = ResultsCard.footer(Mode.MEXICANO, texts);
                int footerWidth = ResultsCard.textWidth(g, footer);
                int footerLeft = ResultsCard.WIDTH / 2 - footerWidth / 2;
                assertThat(footerLeft).as("%s footer left", language)
                        .isGreaterThanOrEqualTo(ResultsCard.PADDING);
                assertThat(footerLeft + footerWidth).as("%s footer right", language)
                        .isLessThanOrEqualTo(ResultsCard.WIDTH - ResultsCard.PADDING);
            } finally {
                g.dispose();
            }
        }
    }

    @Test
    void mexicanoCardRendersWithExpectedSize() throws IOException {
        File directory = new File("build/cards");
        assertThat(directory.mkdirs() || directory.isDirectory()).isTrue();

        byte[] png = ResultsCard.png(mexicanoExample(), DATE, TEXTS);
        BufferedImage image = read(png);
        ImageIO.write(image, "png", new File(directory, "mexicano.png"));

        assertThat(image.getWidth()).isEqualTo(1080);
        assertThat(image.getHeight()).isEqualTo(640 + 64 + 84 * 5 + 100);
    }

    @Test
    void mexicanoPlayerWithoutMatchesIsLastAndOffThePodium() {
        List<Standing> rows = Standings.of(mexicanoExample());

        assertThat(rows.get(rows.size() - 1).player().name()).isEqualTo("Дарья");
        assertThat(rows.get(rows.size() - 1).played()).isZero();
        assertThat(rows.subList(0, 3)).allSatisfy(row -> assertThat(row.played()).isPositive());
    }

    private static Tournament mexicanoExample() {
        List<Player> players = players("Анна", "Борис", "Вера", "Глеб", "Дарья");
        Round round = new Round(1,
                List.of(match(players.get(0), players.get(1), players.get(2), players.get(3), 21, 15)),
                List.of(players.get(4)));
        return tournament(Mode.MEXICANO, players, List.of(round));
    }

    @Test
    void withoutFinishedRoundsThereIsNoImage() {
        List<Player> players = players("Анна", "Борис", "Вера", "Глеб");
        Tournament withoutRounds = tournament(Mode.AMERICANO, players, List.of());
        assertThatThrownBy(() -> ResultsCard.png(withoutRounds, DATE, TEXTS))
                .isInstanceOf(IllegalArgumentException.class);

        Round unfinished = new Round(1,
                List.of(match(players.get(0), players.get(1), players.get(2), players.get(3), null, null)),
                List.of());
        Tournament onlyUnfinished = tournament(Mode.MEXICANO, players, List.of(unfinished));
        assertThatThrownBy(() -> ResultsCard.png(onlyUnfinished, DATE, TEXTS))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Tournament example(int players) {
        List<Player> list = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            list.add(new Player(i, players == 16 ? longName(i) : shortName(i)));
        }
        if (players == 4) {
            return tournament(Mode.AMERICANO, list, List.of(
                    round(1, match(list.get(0), list.get(1), list.get(2), list.get(3), 21, 15)),
                    round(2, match(list.get(0), list.get(1), list.get(2), list.get(3), 15, 21)),
                    round(3, match(list.get(0), list.get(1), list.get(2), list.get(3), 21, 10))));
        }
        if (players == 8) {
            int[][] first = {{21, 15}, {19, 21}, {21, 9}, {15, 21}, {21, 11}, {9, 21}, {21, 19}};
            int[][] second = {{21, 15}, {15, 21}, {21, 19}, {21, 9}, {19, 21}, {21, 11}, {15, 21}};
            List<Round> rounds = new ArrayList<>();
            for (int i = 0; i < first.length; i++) {
                rounds.add(round(i + 1,
                        match(list.get(0), list.get(1), list.get(2), list.get(3), first[i][0], first[i][1]),
                        match(list.get(4), list.get(5), list.get(6), list.get(7), second[i][0], second[i][1])));
            }
            return tournament(Mode.AMERICANO, list, rounds);
        }
        List<Round> rounds = List.of(
                round(1,
                        match(list.get(0), list.get(1), list.get(2), list.get(3), 21, 0),
                        match(list.get(4), list.get(5), list.get(6), list.get(7), 21, 0),
                        match(list.get(8), list.get(9), list.get(10), list.get(11), 21, 0),
                        match(list.get(12), list.get(13), list.get(14), list.get(15), 21, 0)),
                round(2,
                        match(list.get(0), list.get(2), list.get(1), list.get(3), 21, 0),
                        match(list.get(4), list.get(6), list.get(5), list.get(7), 21, 0),
                        match(list.get(8), list.get(10), list.get(9), list.get(11), 21, 0),
                        match(list.get(12), list.get(14), list.get(13), list.get(15), 21, 0)),
                round(3,
                        match(list.get(0), list.get(4), list.get(2), list.get(6), 21, 0),
                        match(list.get(1), list.get(5), list.get(3), list.get(7), 21, 0),
                        match(list.get(8), list.get(12), list.get(10), list.get(14), 21, 0),
                        match(list.get(9), list.get(13), list.get(11), list.get(15), 21, 0)),
                round(4,
                        match(list.get(0), list.get(8), list.get(4), list.get(12), 21, 0),
                        match(list.get(1), list.get(9), list.get(5), list.get(13), 21, 0),
                        match(list.get(2), list.get(10), list.get(6), list.get(14), 21, 0),
                        match(list.get(3), list.get(11), list.get(7), list.get(15), 21, 0)));
        return tournament(Mode.AMERICANO, list, rounds);
    }

    private static String shortName(int index) {
        String[] names = {"Александр", "Константин Петров", "Анна", "Борис",
                "Екатерина Соколова", "Иван", "Вера", "Миша",
                "Даша", "Егор", "Женя", "Зоя", "Глеб", "Олег", "Павел", "Юля"};
        return names[index];
    }

    private static String longName(int index) {
        String full = "Игрок №" + index + " Александр Константинович Петров";
        return full.substring(0, 30);
    }

    private static String rounds(int n) {
        return n + " " + ResultsCard.plural(n, "раунд", "раунда", "раундов");
    }

    private static Tournament tournament(Mode mode, List<Player> players, List<Round> rounds) {
        return new Tournament(mode, new Scoring(ScoringType.RACE_TO, 21), 1,
                players, List.of(), rounds, false);
    }

    private static List<Player> players(String... names) {
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            players.add(new Player(i, names[i]));
        }
        return players;
    }

    private static Round round(int number, Match... matches) {
        return round(number, List.of(), matches);
    }

    private static Round round(int number, List<Player> resting, Match... matches) {
        return new Round(number, List.of(matches), resting);
    }

    private static Match match(Player a, Player b, Player c, Player d, Integer first, Integer second) {
        Score score = first == null ? null : new Score(first, second);
        return new Match(1, new Pair(a, b), new Pair(c, d), score);
    }

    private static BufferedImage read(byte[] png) {
        try {
            return ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Color pixelAt(BufferedImage image, int x, int y) {
        return new Color(image.getRGB(x, y));
    }

    private static int countNear(BufferedImage image, int row, Color color) {
        int top = 640 + 64 + row * 84;
        int from = ResultsCard.diffColumnX() - 90;
        int to = ResultsCard.diffColumnX();
        int count = 0;
        for (int y = top; y < top + 84; y++) {
            for (int x = from; x < to; x++) {
                Color pixel = pixelAt(image, x, y);
                int distance = Math.abs(pixel.getRed() - color.getRed())
                        + Math.abs(pixel.getGreen() - color.getGreen())
                        + Math.abs(pixel.getBlue() - color.getBlue());
                if (distance < 120) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int lightPixels(BufferedImage image, int from, int to, int top, int bottom) {
        int count = 0;
        for (int y = top; y < bottom; y++) {
            for (int x = from; x < to; x++) {
                Color pixel = pixelAt(image, x, y);
                if (pixel.getRed() > 150 && pixel.getGreen() > 170 && pixel.getBlue() > 190) {
                    count++;
                }
            }
        }
        return count;
    }

    private static Graphics2D scratch() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g;
    }
}
