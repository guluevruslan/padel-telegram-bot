package padel.engine;

import padel.i18n.Language;
import padel.i18n.Texts;

public class TournamentException extends RuntimeException {
    private final String key;
    private final Object[] args;

    public TournamentException(String key, Object... args) {
        super(Texts.of(Language.EN).get(key, args));
        this.key = key;
        this.args = args.clone();
    }

    public String key() {
        return key;
    }

    public Object[] args() {
        return args.clone();
    }
}
