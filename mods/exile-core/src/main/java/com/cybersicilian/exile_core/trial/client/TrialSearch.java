package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/**
 * A trial list's search line and filter chips: the Ledger's {@link ListSearch} in Dusk ink, remembering what it kept
 * until the words, the filters or the rows change (the item list runs to thousands). Hand it a new list object when the
 * rows' state changes, so its filters are asked again.
 */
final class TrialSearch<T> {
    static final ListSearch.Ink INK = new ListSearch.Ink(TrialUi.TEXT, TrialUi.MUTED, TrialUi.GILT, TrialUi.EDGE,
            DuskArt.opaque(Dusk.SLOT));

    private final ListSearch<T> search;
    private int changes;

    TrialSearch(String hint, Function<T, String> words, Runnable onChange) {
        search = new ListSearch<>(Component.literal(hint), words, 1) {
            private List<T> siftedFrom = List.of();
            private String siftedFor = "";
            private int siftedAt = -1;
            private List<T> sifted = List.of();
            private final Map<String, Long> counts = new HashMap<>();
            private List<T> countedFrom = List.of();

            @Override
            protected void changed() {
                super.changed();
                changes++;
                onChange.run();
            }

            @Override
            protected List<T> sift(List<T> all, String typed, Predicate<T> filters) {
                if (all != siftedFrom || siftedAt != changes || !typed.equals(siftedFor)) {
                    sifted = super.sift(all, typed, filters);
                    siftedFrom = all;
                    siftedFor = typed;
                    siftedAt = changes;
                }
                return sifted;
            }

            @Override
            protected long count(Filter<T> f, List<T> all) {
                if (all != countedFrom) {
                    counts.clear();
                    countedFrom = all;
                }
                return counts.computeIfAbsent(f.group() + "/" + f.id(), k -> super.count(f, all));
            }
        };
        search.inked(INK);
    }

    /** Draws the line and the chips across {@code w}; returns the y under them. */
    int draw(TrialUi.Ctx c, int x, int y, int w, List<T> all, List<ListSearch.Filter<T>> filters) {
        return search.draw(c.g(), c.font(), x, y, w, all, filters, c.spots());
    }

    /** The rows the last draw kept. */
    List<T> kept() { return search.kept(); }

    /** The first row to draw of {@code n} when {@code rows} fit in the box; the wheel over it scrolls. */
    int from(int n, int rows, int x, int y, int w, int h) { return search.scroll().from(n, rows, x, y, w, h); }

    void blur() { search.focus(false); }

    boolean key(int key, int scan, int mods) { return search.keyPressed(key, scan, mods); }

    boolean typed(char ch, int mods) { return search.charTyped(ch, mods); }

    boolean scrolled(double mx, double my, double dy) { return search.scrolled(mx, my, dy); }
}
