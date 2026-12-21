package padel.session;

import padel.domain.Mode;
import padel.domain.ScoringType;
import padel.domain.Tournament;
import padel.i18n.Language;
import padel.i18n.Texts;

import java.util.List;
import java.util.Objects;

public record ChatSession(
        long chatId,
        long ownerId,
        Phase phase,
        Mode mode,
        ScoringType scoringType,
        Integer points,
        Integer courts,
        List<String> names,
        Tournament tournament,
        Language language) {

    public ChatSession {
        Objects.requireNonNull(phase, "phase");
        names = List.copyOf(Objects.requireNonNull(names, "names"));
    }

    public Texts texts() {
        return Texts.of(language == null ? Language.RU : language);
    }

    public ChatSession withPhase(Phase phase) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withMode(Mode mode) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withScoringType(ScoringType scoringType) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withPoints(Integer points) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withCourts(Integer courts) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withNames(List<String> names) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withTournament(Tournament tournament) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }

    public ChatSession withLanguage(Language language) {
        return new ChatSession(chatId, ownerId, phase, mode, scoringType, points, courts, names, tournament, language);
    }
}
