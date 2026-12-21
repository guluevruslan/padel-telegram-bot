package padel.engine;

import padel.domain.Match;
import padel.domain.Mode;
import padel.domain.Pair;
import padel.domain.Player;
import padel.domain.Round;
import padel.domain.Standing;
import padel.domain.Standings;
import padel.domain.Tournament;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.HashSet;
import java.util.Set;

public final class MexicanoPairing {
    private final RestPicker restPicker = new RestPicker();

    public Round nextRound(Tournament t, Random random) {
        Objects.requireNonNull(t, "t");
        Objects.requireNonNull(random, "random");
        if (t.mode() != Mode.MEXICANO) {
            throw new IllegalArgumentException("mexicano pairing needs MEXICANO mode: " + t.mode());
        }

        int n = t.players().size();
        int occupied = Math.min(t.courts(), n / 4);
        List<Player> resting = restPicker.pick(t.players(), t.rounds(), n - 4 * occupied, random);
        List<Player> playing = playingOrder(t, resting, random);

        List<Match> matches = new ArrayList<>(occupied);
        for (int i = 0; i < occupied; i++) {
            Player one = playing.get(4 * i);
            Player two = playing.get(4 * i + 1);
            Player three = playing.get(4 * i + 2);
            Player four = playing.get(4 * i + 3);
            matches.add(new Match(i + 1, new Pair(one, four), new Pair(two, three), null));
        }
        return new Round(number(t), matches, resting);
    }

    private static int number(Tournament t) {
        if (t.rounds().isEmpty()) {
            return 1;
        }
        return t.rounds().get(t.rounds().size() - 1).number() + 1;
    }

    private static List<Player> playingOrder(Tournament t, List<Player> resting, Random random) {
        Set<Player> restingSet = new HashSet<>(resting);
        List<Player> playing = new ArrayList<>(t.players().size() - resting.size());
        for (Player player : t.players()) {
            if (!restingSet.contains(player)) {
                playing.add(player);
            }
        }
        if (t.rounds().isEmpty()) {
            Collections.shuffle(playing, random);
            return playing;
        }
        Map<Player, Integer> place = new HashMap<>();
        List<Standing> standings = Standings.of(t);
        for (int i = 0; i < standings.size(); i++) {
            place.put(standings.get(i).player(), i);
        }
        playing.sort(Comparator.comparingInt(place::get));

        List<Player> played = new ArrayList<>();
        List<Player> fresh = new ArrayList<>();
        for (Player player : playing) {
            (standings.get(place.get(player)).played() > 0 ? played : fresh).add(player);
        }
        if (fresh.isEmpty()) {
            return playing;
        }
        List<Player> ordered = new ArrayList<>(playing.size());
        ordered.addAll(played.subList(0, played.size() / 2));
        ordered.addAll(fresh);
        ordered.addAll(played.subList(played.size() / 2, played.size()));
        return ordered;
    }
}
