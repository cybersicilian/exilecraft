package com.cybersicilian.exile.rules.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Deals copies of titles onto a library's shelves the way readers leave them. Titles stand near their neighbours in
 * the list (a section at a time), but a pile holds whatever was put back there: piles are uneven, some places are
 * bare, one title's copies are spread through its section, and a pile holds a title twice only when nothing else is
 * left to stand in it.
 */
public final class Shelving {
    private static final int BARE_ONE_IN = 7;

    private Shelving() {
    }

    /** How many titles fit, every copy of each, on {@code places} piles of up to {@code perPile} books. */
    public static int room(int copies, int places, int perPile) {
        return places * perPile / copies;
    }

    /**
     * The titles (by index, 0 to {@code titles - 1}) in each pile, one list a place, in shelf order. Titles past
     * {@link #room} are left off. The same seed always deals the same shelves.
     *
     * @param section how many titles in a row are jumbled together
     */
    public static List<List<Integer>> deal(int titles, int copies, int places, int perPile, int section, long seed) {
        Random random = new Random(seed);
        int shelved = Math.min(titles, room(copies, places, perPile));
        int left = shelved * copies;
        int next = 0;
        List<Integer> loose = new ArrayList<>(); // copies of the section in hand, not yet on a shelf
        List<List<Integer>> piles = new ArrayList<>(places);
        for (int place = 0; place < places; place++) {
            int rest = places - place - 1;
            int size = size(random, left, rest, perPile);
            List<Integer> pile = new ArrayList<>(size);
            while (pile.size() < size) {
                List<Integer> fresh = new ArrayList<>(loose);
                fresh.removeAll(pile);
                if (fresh.isEmpty() && next < shelved) {
                    int end = shelved - next < 2 * section ? shelved : next + section; // the last takes the odd ones in
                    for (; next < end; next++) {
                        for (int copy = 0; copy < copies; copy++) {
                            loose.add(next);
                        }
                    }
                    continue;
                }
                List<Integer> from = fresh.isEmpty() ? loose : fresh;
                Integer book = from.get(random.nextInt(from.size()));
                loose.remove(book);
                pile.add(book);
            }
            left -= size;
            piles.add(List.copyOf(pile));
        }
        return List.copyOf(piles);
    }

    /** A pile's size: about what is left per place, give or take, and never so few that the rest won't fit after it. */
    private static int size(Random random, int left, int rest, int perPile) {
        int least = Math.max(0, left - rest * perPile);
        int most = Math.min(perPile, left);
        if (least == 0 && random.nextInt(BARE_ONE_IN) == 0) {
            return 0;
        }
        double even = left / (double) (rest + 1) * BARE_ONE_IN / (BARE_ONE_IN - 1); // the bare places' share
        int size = (int) Math.round(even + (random.nextDouble() * 2.0 - 1.0) * perPile / 2.0);
        return Math.clamp(size, least, most);
    }
}
