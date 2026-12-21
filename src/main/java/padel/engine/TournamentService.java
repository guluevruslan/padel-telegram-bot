package padel.engine;

import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Score;
import padel.domain.Scoring;
import padel.domain.Tournament;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class TournamentService {
    private static final int MIN_PLAYERS = 4;
    private static final int MAX_PLAYERS = 16;
    private static final int MIN_COURTS = 1;
    private static final int MAX_COURTS = 4;
    private static final int MAX_NAME_LENGTH = 30;

    private final Random random;
    private final MexicanoPairing mexicanoPairing = new MexicanoPairing();

    public TournamentService(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public Tournament start(Mode mode, Scoring scoring, int courts, List<String> names) {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(scoring, "scoring");
        Objects.requireNonNull(names, "names");
        checkCourts(courts);
        List<Player> players = players(names);

        if (mode == Mode.AMERICANO) {
            List<Round> schedule = AmericanoScheduler.schedule(players, courts, random);
            return new Tournament(mode, scoring, courts, players, schedule, List.of(schedule.get(0)), false);
        }
        Tournament empty = new Tournament(mode, scoring, courts, players, List.of(), List.of(), false);
        Round first = mexicanoPairing.nextRound(empty, random);
        return new Tournament(mode, scoring, courts, players, List.of(), List.of(first), false);
    }

    public Tournament recordScore(Tournament t, int round, int court, Score score) {
        Objects.requireNonNull(t, "t");
        Objects.requireNonNull(score, "score");
        checkNotFinished(t);
        Round current = currentRound(t);
        if (round < current.number()) {
            throw new TournamentException("error.scorePastRound");
        }
        if (round > current.number()) {
            throw new TournamentException("error.roundNotStarted", round);
        }
        if (!t.scoring().isValid(score.first(), score.second())) {
            throw new TournamentException("error.invalidScore", score.first(), score.second());
        }
        List<Match> matches = new ArrayList<>(current.matches());
        int index = indexOfCourt(matches, court);
        if (index < 0) {
            throw new TournamentException("error.noCourt", round, court);
        }
        matches.set(index, matches.get(index).withScore(score));
        Round updated = new Round(current.number(), matches, current.resting());
        return withRounds(t, replaceLast(t.rounds(), updated));
    }

    public Tournament correctScore(Tournament t, int round, int court, Score score) {
        Objects.requireNonNull(t, "t");
        Objects.requireNonNull(score, "score");
        checkNotFinished(t);
        int index = indexOfRound(t.rounds(), round);
        if (index < 0) {
            throw new TournamentException("error.correctNoRound", round);
        }
        Round target = t.rounds().get(index);
        if (!target.isComplete()) {
            throw new TournamentException("error.correctRoundIncomplete", round);
        }
        if (!t.scoring().isValid(score.first(), score.second())) {
            throw new TournamentException("error.invalidScore", score.first(), score.second());
        }
        List<Match> matches = new ArrayList<>(target.matches());
        int matchIndex = indexOfCourt(matches, court);
        if (matchIndex < 0) {
            throw new TournamentException("error.noCourt", round, court);
        }
        matches.set(matchIndex, matches.get(matchIndex).withScore(score));
        Round updated = new Round(target.number(), matches, target.resting());
        List<Round> rounds = new ArrayList<>(t.rounds());
        rounds.set(index, updated);
        return withRounds(t, rounds);
    }

    public boolean canAdvance(Tournament t) {
        Objects.requireNonNull(t, "t");
        if (t.finished() || t.rounds().isEmpty()) {
            return false;
        }
        if (!t.rounds().get(t.rounds().size() - 1).isComplete()) {
            return false;
        }
        return t.mode() != Mode.AMERICANO || t.rounds().size() < t.schedule().size();
    }

    public Tournament nextRound(Tournament t) {
        Objects.requireNonNull(t, "t");
        checkNotFinished(t);
        Round current = currentRound(t);
        if (!current.isComplete()) {
            throw new TournamentException("error.enterAllScores", current.number());
        }
        Round next;
        if (t.mode() == Mode.AMERICANO) {
            if (t.rounds().size() >= t.schedule().size()) {
                throw new TournamentException("error.lastRound");
            }
            next = t.schedule().get(t.rounds().size());
        } else {
            next = mexicanoPairing.nextRound(t, random);
        }
        List<Round> rounds = new ArrayList<>(t.rounds());
        rounds.add(next);
        return withRounds(t, rounds);
    }

    public Tournament chooseRound(Tournament t, int target) {
        Objects.requireNonNull(t, "t");
        checkNotFinished(t);
        if (t.mode() != Mode.AMERICANO) {
            throw new TournamentException("error.chooseRoundOnlyAmericano");
        }
        if (target < 1 || target > t.schedule().size()) {
            throw new TournamentException("error.noRoundInSchedule", target);
        }
        if (target <= t.rounds().size()) {
            throw new TournamentException("error.roundAlreadyStarted", target);
        }
        Round current = currentRound(t);
        boolean append = current.isComplete();
        if (!append && hasScore(current)) {
            throw new TournamentException("error.enterAllScores", current.number());
        }
        List<Round> schedule = new ArrayList<>(t.schedule());
        Round chosen = schedule.remove(target - 1);
        int insertAt = append ? t.rounds().size() : t.rounds().size() - 1;
        schedule.add(insertAt, chosen);
        for (int i = 0; i < schedule.size(); i++) {
            Round round = schedule.get(i);
            schedule.set(i, new Round(i + 1, round.matches(), round.resting()));
        }
        List<Round> rounds;
        if (append) {
            rounds = new ArrayList<>(t.rounds());
            rounds.add(schedule.get(insertAt));
        } else {
            rounds = new ArrayList<>(t.rounds());
            rounds.set(rounds.size() - 1, schedule.get(insertAt));
        }
        return new Tournament(t.mode(), t.scoring(), t.courts(), t.players(), schedule, rounds, t.finished());
    }

    private static boolean hasScore(Round round) {
        for (Match match : round.matches()) {
            if (match.score() != null) {
                return true;
            }
        }
        return false;
    }

    public Tournament finish(Tournament t) {
        Objects.requireNonNull(t, "t");
        checkNotFinished(t);
        List<Round> rounds = new ArrayList<>(t.rounds());
        if (!rounds.isEmpty() && !rounds.get(rounds.size() - 1).isComplete()) {
            Round last = rounds.get(rounds.size() - 1);
            if (t.mode() == Mode.MEXICANO) {
                Round kept = withScoredMatches(last);
                if (kept.matches().isEmpty()) {
                    rounds.remove(rounds.size() - 1);
                } else {
                    rounds.set(rounds.size() - 1, kept);
                }
            } else {
                rounds.remove(rounds.size() - 1);
            }
        }
        return new Tournament(t.mode(), t.scoring(), t.courts(), t.players(), t.schedule(), rounds, true);
    }

    private static Round withScoredMatches(Round round) {
        List<Match> scored = new ArrayList<>();
        for (Match match : round.matches()) {
            if (match.score() != null) {
                scored.add(match);
            }
        }
        return new Round(round.number(), scored, round.resting());
    }

    private static void checkCourts(int courts) {
        if (courts < MIN_COURTS || courts > MAX_COURTS) {
            throw new TournamentException("error.courtsCount", MIN_COURTS, MAX_COURTS, courts);
        }
    }

    private static List<Player> players(List<String> names) {
        if (names.size() < MIN_PLAYERS || names.size() > MAX_PLAYERS) {
            throw new TournamentException("error.playersCount", MIN_PLAYERS, MAX_PLAYERS, names.size());
        }
        List<Player> players = new ArrayList<>(names.size());
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < names.size(); i++) {
            String raw = names.get(i);
            if (raw == null) {
                throw new TournamentException("error.playerNameMissing");
            }
            String name = raw.strip();
            if (name.isEmpty()) {
                throw new TournamentException("error.playerNameEmpty");
            }
            if (name.length() > MAX_NAME_LENGTH) {
                throw new TournamentException("error.playerNameTooLong", MAX_NAME_LENGTH, name);
            }
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                throw new TournamentException("error.playerNameDuplicate", name);
            }
            players.add(new Player(i, name));
        }
        return players;
    }

    private static void checkNotFinished(Tournament t) {
        if (t.finished()) {
            throw new TournamentException("error.tournamentFinished");
        }
    }

    private static Round currentRound(Tournament t) {
        if (t.rounds().isEmpty()) {
            throw new TournamentException("error.noRounds");
        }
        return t.rounds().get(t.rounds().size() - 1);
    }

    private static int indexOfRound(List<Round> rounds, int number) {
        for (int i = 0; i < rounds.size(); i++) {
            if (rounds.get(i).number() == number) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOfCourt(List<Match> matches, int court) {
        for (int i = 0; i < matches.size(); i++) {
            if (matches.get(i).court() == court) {
                return i;
            }
        }
        return -1;
    }

    private static List<Round> replaceLast(List<Round> rounds, Round updated) {
        List<Round> copy = new ArrayList<>(rounds);
        copy.set(copy.size() - 1, updated);
        return copy;
    }

    private static Tournament withRounds(Tournament t, List<Round> rounds) {
        return new Tournament(t.mode(), t.scoring(), t.courts(), t.players(), t.schedule(), rounds, t.finished());
    }
}
