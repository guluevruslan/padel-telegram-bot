package padel.bot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import padel.domain.Mode;
import padel.domain.ScoringType;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CallbackDataTest {
    static Stream<String> brokenData() {
        return Stream.of(
                "",
                ":",
                "::1",
                "unknown",
                "unknown:1",
                "mode_americano:1",
                "points",
                "points:",
                "points:abc",
                "points:1:2",
                "points:-1",
                "points:12.5",
                "next",
                "next:0",
                "next:2:3",
                "next:99999999999",
                "history",
                "history:",
                "history:0",
                "history:-1",
                "history:abc",
                "history:1:2",
                "history:99999999999",
                "future",
                "future:",
                "future:0",
                "future:-1",
                "future:abc",
                "future:1:2",
                "future:99999999999",
                "pick",
                "pick:1",
                "pick:1:2",
                "pick:0:1:2",
                "pick:1:0:2",
                "pick:1:2:-1",
                "pick:abc:2:3",
                "pick:1:2:3:4",
                "remove_player:0",
                "remove_player:4:4",
                "remove_player:0:0",
                "remove_player:0:1:2",
                "remove_player:abc:4",
                "edit:1",
                "edit:1:2:3",
                "edit:x:2",
                "winner:1:1",
                "winner:1:1:0",
                "winner:1:1:0:0",
                "winner:1:1:5",
                "first_won",
                "first_won:1",
                "first_won:0:1",
                "first_won:1:0",
                "first_won:1:2:3",
                "edit:0:1",
                "score:0:1:21:15",
                "score:1:1:21",
                "score:1:1:21:15:0",
                "score:1:1:21:15:",
                "score::1:21:15",
                "correct",
                "correct:",
                "correct:0",
                "correct:-1",
                "correct:abc",
                "correct:1:2",
                "correct_court",
                "correct_court:1",
                "correct_court:0:1",
                "correct_court:1:0",
                "correct_court:1:2:3",
                "correct_court:x:1",
                "correct_first_won",
                "correct_first_won:1",
                "correct_first_won:0:1",
                "correct_first_won:1:0",
                "correct_first_won:1:2:3",
                "correct_score",
                "correct_score:1:1:21",
                "correct_score:0:1:21:15",
                "correct_score:1:0:21:15",
                "correct_score:1:1:21:15:0",
                "correct_score::1:21:15",
                "  points:21",
                "points:21 ",
                "score 1 1 21 15");
    }

    @Test
    void buildsAndParsesActionsWithoutArguments() {
        assertThat(CallbackData.parse(CallbackData.LANGUAGE))
                .contains(new CallbackData(CallbackData.LANGUAGE, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.LANGUAGE_RU))
                .contains(new CallbackData(CallbackData.LANGUAGE_RU, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.LANGUAGE_EN))
                .contains(new CallbackData(CallbackData.LANGUAGE_EN, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.LANGUAGE_ES))
                .contains(new CallbackData(CallbackData.LANGUAGE_ES, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.mode(Mode.AMERICANO)))
                .contains(new CallbackData(CallbackData.MODE_AMERICANO, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.mode(Mode.MEXICANO)))
                .contains(new CallbackData(CallbackData.MODE_MEXICANO, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.scoring(ScoringType.RACE_TO)))
                .contains(new CallbackData(CallbackData.SCORING_RACE, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.scoring(ScoringType.TOTAL)))
                .contains(new CallbackData(CallbackData.SCORING_TOTAL, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.pointsOther()))
                .contains(new CallbackData(CallbackData.POINTS_OTHER, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.remove()))
                .contains(new CallbackData(CallbackData.REMOVE, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.start()))
                .contains(new CallbackData(CallbackData.START, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.table()))
                .contains(new CallbackData(CallbackData.TABLE, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.back()))
                .contains(new CallbackData(CallbackData.BACK, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.finish()))
                .contains(new CallbackData(CallbackData.FINISH, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.finishYes()))
                .contains(new CallbackData(CallbackData.FINISH_YES, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.finishNo()))
                .contains(new CallbackData(CallbackData.FINISH_NO, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.restartYes()))
                .contains(new CallbackData(CallbackData.RESTART_YES, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.restartNo()))
                .contains(new CallbackData(CallbackData.RESTART_NO, -1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.newTournament()))
                .contains(new CallbackData(CallbackData.NEW, -1, -1, -1, -1));
    }

    @Test
    void buildsAndParsesSingleArgumentActions() {
        assertThat(CallbackData.parse(CallbackData.points(21)))
                .contains(new CallbackData(CallbackData.POINTS, -1, -1, 21, -1));
        assertThat(CallbackData.parse(CallbackData.courts(3)))
                .contains(new CallbackData(CallbackData.COURTS, -1, -1, 3, -1));
        assertThat(CallbackData.parse(CallbackData.next(5)))
                .contains(new CallbackData(CallbackData.NEXT, 5, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.results(7)))
                .contains(new CallbackData(CallbackData.RESULTS, 7, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.history(2)))
                .contains(new CallbackData(CallbackData.HISTORY, 2, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.history(1)))
                .contains(new CallbackData(CallbackData.HISTORY, 1, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.future(3)))
                .contains(new CallbackData(CallbackData.FUTURE, 3, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.future(1)))
                .contains(new CallbackData(CallbackData.FUTURE, 1, -1, -1, -1));
    }

    @Test
    void buildsAndParsesPickWithControlNumber() {
        assertThat(CallbackData.parse(CallbackData.pick(2, 5, 123456)))
                .contains(new CallbackData(CallbackData.PICK, 2, -1, 5, 123456));
        assertThat(CallbackData.parse(CallbackData.pick(1, 5, 0)))
                .contains(new CallbackData(CallbackData.PICK, 1, -1, 5, 0));
        assertThat(CallbackData.parse(CallbackData.pick(3, 4, Integer.MAX_VALUE)))
                .contains(new CallbackData(CallbackData.PICK, 3, -1, 4, Integer.MAX_VALUE));
    }

    @Test
    void buildsAndParsesRemovePlayerWithListSize() {
        assertThat(CallbackData.parse(CallbackData.removePlayer(2, 4)))
                .contains(new CallbackData(CallbackData.REMOVE_PLAYER, -1, -1, 2, 4));
        assertThat(CallbackData.parse(CallbackData.removePlayer(0, 1)))
                .contains(new CallbackData(CallbackData.REMOVE_PLAYER, -1, -1, 0, 1));
        assertThat(CallbackData.parse(CallbackData.removePlayer(15, 16)))
                .contains(new CallbackData(CallbackData.REMOVE_PLAYER, -1, -1, 15, 16));
    }

    @Test
    void buildsAndParsesRoundAndCourtActions() {
        assertThat(CallbackData.parse(CallbackData.edit(2, 3)))
                .contains(new CallbackData(CallbackData.EDIT, 2, 3, -1, -1));
        assertThat(CallbackData.parse(CallbackData.firstWon(2, 3)))
                .contains(new CallbackData(CallbackData.FIRST_WON, 2, 3, -1, -1));
        assertThat(CallbackData.parse(CallbackData.score(2, 3, 21, 15)))
                .contains(new CallbackData(CallbackData.SCORE, 2, 3, 21, 15));
    }

    @Test
    void buildsAndParsesCorrectionActions() {
        assertThat(CallbackData.parse(CallbackData.correct(7)))
                .contains(new CallbackData(CallbackData.CORRECT, 7, -1, -1, -1));
        assertThat(CallbackData.parse(CallbackData.correctCourt(7, 2)))
                .contains(new CallbackData(CallbackData.CORRECT_COURT, 7, 2, -1, -1));
        assertThat(CallbackData.parse(CallbackData.correctFirstWon(7, 2)))
                .contains(new CallbackData(CallbackData.CORRECT_FIRST_WON, 7, 2, -1, -1));
        assertThat(CallbackData.parse(CallbackData.correctScore(7, 2, 21, 15)))
                .contains(new CallbackData(CallbackData.CORRECT_SCORE, 7, 2, 21, 15));
        assertThat(CallbackData.parse(CallbackData.correctScore(1, 1, 0, 21)))
                .contains(new CallbackData(CallbackData.CORRECT_SCORE, 1, 1, 0, 21));
    }

    @Test
    void builtDataIsExactString() {
        assertThat(CallbackData.LANGUAGE).isEqualTo("language");
        assertThat(CallbackData.LANGUAGE_RU).isEqualTo("language_ru");
        assertThat(CallbackData.LANGUAGE_EN).isEqualTo("language_en");
        assertThat(CallbackData.LANGUAGE_ES).isEqualTo("language_es");
        assertThat(CallbackData.mode(Mode.AMERICANO)).isEqualTo("mode_americano");
        assertThat(CallbackData.points(16)).isEqualTo("points:16");
        assertThat(CallbackData.removePlayer(0, 4)).isEqualTo("remove_player:0:4");
        assertThat(CallbackData.edit(12, 4)).isEqualTo("edit:12:4");
        assertThat(CallbackData.firstWon(1, 2)).isEqualTo("first_won:1:2");
        assertThat(CallbackData.score(3, 1, 21, 20)).isEqualTo("score:3:1:21:20");
        assertThat(CallbackData.next(4)).isEqualTo("next:4");
        assertThat(CallbackData.results(4)).isEqualTo("results:4");
        assertThat(CallbackData.history(4)).isEqualTo("history:4");
        assertThat(CallbackData.future(4)).isEqualTo("future:4");
        assertThat(CallbackData.pick(2, 5, 123456)).isEqualTo("pick:2:5:123456");
        assertThat(CallbackData.pick(1, 5, 0)).isEqualTo("pick:1:5:0");
        assertThat(CallbackData.correct(7)).isEqualTo("correct:7");
        assertThat(CallbackData.correctCourt(7, 2)).isEqualTo("correct_court:7:2");
        assertThat(CallbackData.correctFirstWon(7, 2)).isEqualTo("correct_first_won:7:2");
        assertThat(CallbackData.correctScore(7, 2, 21, 15)).isEqualTo("correct_score:7:2:21:15");
    }

    @Test
    void correctionDataFitsTelegramLimit() {
        assertThat(CallbackData.correct(99).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.correctCourt(99, 4).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.correctFirstWon(99, 4).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.correctScore(99, 4, 63, 63).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
    }

    @Test
    void builtDataFitsTelegramLimit() {
        assertThat(CallbackData.score(63, 4, 63, 62).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.firstWon(63, 4).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.removePlayer(15, 16).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.future(999).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
        assertThat(CallbackData.pick(16, 16, Integer.MAX_VALUE).getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(64);
    }

    @ParameterizedTest
    @NullSource
    @MethodSource("brokenData")
    void brokenDataGivesEmptyOptional(String data) {
        Optional<CallbackData> parsed = CallbackData.parse(data);

        assertThat(parsed).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "language", "language_ru", "language_en", "language_es",
            "score:1:1:21:15", "points:21", "next:3", "start", "edit:2:1", "first_won:4:2",
            "history:1", "history:12",
            "future:1", "future:12",
            "pick:1:2:0", "pick:3:5:999999", "pick:16:16:2147483647",
            "remove_player:0:4", "remove_player:3:4", "remove_player:0:1",
            "correct:1", "correct:99",
            "correct_court:1:1", "correct_court:99:4",
            "correct_first_won:1:1", "correct_first_won:99:4",
            "correct_score:1:1:21:15", "correct_score:99:4:63:63"})
    void validDataIsAccepted(String data) {
        assertThat(CallbackData.parse(data)).isPresent();
    }

    @Test
    void parseRejectsUnknownActionEvenWithValidNumbers() {
        assertThat(CallbackData.parse("reset:1:2")).isEmpty();
        assertThat(CallbackData.parse("Score:1:1:21:15")).isEmpty();
    }

    @Test
    void buildersRejectInvalidArguments() {
        assertThatThrownBy(() -> CallbackData.points(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.points(-5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.courts(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.removePlayer(-1, 4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.removePlayer(0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.removePlayer(4, 4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.removePlayer(0, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.next(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.results(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.history(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.history(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.future(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.future(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.pick(0, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.pick(1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.pick(1, 1, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.edit(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.edit(1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.firstWon(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.firstWon(1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.firstWon(-1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correct(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correct(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctCourt(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctCourt(1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctFirstWon(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctFirstWon(1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctScore(0, 1, 21, 15))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctScore(1, 0, 21, 15))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctScore(1, 1, -1, 21))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.correctScore(1, 1, 21, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.score(1, 1, -1, 21))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CallbackData.score(1, 1, 21, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CallbackData(null, -1, -1, -1, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CallbackData(" ", -1, -1, -1, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
