package padel.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Standing(Player player, int points, int wins, int diff, int played, int rested) {
    public String averageText(char separator) {
        if (played == 0) {
            return "—";
        }
        BigDecimal average = BigDecimal.valueOf(points)
                .divide(BigDecimal.valueOf(played), 1, RoundingMode.HALF_UP);
        return average.toPlainString().replace('.', separator);
    }
}
