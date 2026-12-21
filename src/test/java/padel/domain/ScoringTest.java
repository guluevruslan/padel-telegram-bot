package padel.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScoringTest {
    @Test
    void rejectsPointsBelowFive() {
        assertThatThrownBy(() -> new Scoring(ScoringType.RACE_TO, 4))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsPointsAboveSixtyThree() {
        assertThatThrownBy(() -> new Scoring(ScoringType.RACE_TO, 64))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsEvenPointsForTotal() {
        assertThatThrownBy(() -> new Scoring(ScoringType.TOTAL, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsBoundaryAndEvenValues() {
        assertThat(new Scoring(ScoringType.RACE_TO, 5).points()).isEqualTo(5);
        assertThat(new Scoring(ScoringType.RACE_TO, 63).points()).isEqualTo(63);
        assertThat(new Scoring(ScoringType.RACE_TO, 16).points()).isEqualTo(16);
        assertThat(new Scoring(ScoringType.TOTAL, 5).points()).isEqualTo(5);
        assertThat(new Scoring(ScoringType.TOTAL, 63).points()).isEqualTo(63);
    }

    @Test
    void raceTo21AcceptsWins() {
        Scoring scoring = new Scoring(ScoringType.RACE_TO, 21);

        assertThat(scoring.isValid(21, 15)).isTrue();
        assertThat(scoring.isValid(0, 21)).isTrue();
        assertThat(scoring.isValid(21, 0)).isTrue();
    }

    @Test
    void raceTo21RejectsInvalidScores() {
        Scoring scoring = new Scoring(ScoringType.RACE_TO, 21);

        assertThat(scoring.isValid(21, 21)).isFalse();
        assertThat(scoring.isValid(20, 15)).isFalse();
        assertThat(scoring.isValid(22, 20)).isFalse();
        assertThat(scoring.isValid(-1, 21)).isFalse();
        assertThat(scoring.isValid(21, -1)).isFalse();
        assertThat(scoring.isValid(15, 15)).isFalse();
        assertThat(scoring.isValid(-5, 10)).isFalse();
    }

    @Test
    void total21AcceptsSums() {
        Scoring scoring = new Scoring(ScoringType.TOTAL, 21);

        assertThat(scoring.isValid(11, 10)).isTrue();
        assertThat(scoring.isValid(21, 0)).isTrue();
        assertThat(scoring.isValid(0, 21)).isTrue();
    }

    @Test
    void total21RejectsInvalidScores() {
        Scoring scoring = new Scoring(ScoringType.TOTAL, 21);

        assertThat(scoring.isValid(11, 11)).isFalse();
        assertThat(scoring.isValid(-1, 22)).isFalse();
        assertThat(scoring.isValid(25, -4)).isFalse();
        assertThat(scoring.isValid(10, 10)).isFalse();
    }
}
