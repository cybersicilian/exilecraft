package com.cybersicilian.exile.rules.chemistry;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * The Chemist's Chart and the flame test (docs/progression/chemistry-early.md §2, #1122). Each element a player has
 * first obtained in its canonical form is <i>isolated</i>: its square fills and Chemistry XP is paid once. Holding a
 * dust or crystal to the bench hearth's flame names its element; a Starfall (fantasy) element not yet isolated is only
 * <i>glimpsed</i>: its square shows as a question mark. Isolating an element clears brew-map fog around where its salt
 * lands, fully ground.
 *
 * <p>State lives in the player's {@link Progress} firsts (kept through death and saved with the rest), under
 * {@value #ISOLATED}, {@value #GLIMPSED} and {@value #FLAMED} keys, so "once" is the firsts set's own guarantee. Pure:
 * which items count, colours and XP amounts are the caller's data.
 */
public final class ElementChart {
    public static final String ISOLATED = "element:", GLIMPSED = "glimpse:", FLAMED = "flame:";

    /** How a square reads: blank, a question mark (a fantasy element glimpsed by flame), or filled. */
    public enum Square { EMPTY, GLIMPSED, FILLED }

    /**
     * One element the Chart can fill.
     *
     * @param symbol  its symbol ("Cu", "Rs")
     * @param fantasy a Starfall element: the flame only glimpses it until it is isolated
     * @param salt    the alchemy ingredient that is its salt on the brew map, or null when it has none that lands
     */
    public record Element(String symbol, boolean fantasy, String salt) {
        public Element {
            if (symbol == null || symbol.isBlank()) throw new IllegalArgumentException("an element needs a symbol");
        }
    }

    /**
     * What the flame showed.
     *
     * @param named whether it named the element (false: a fantasy element glimpsed, "something in the starfall")
     * @param first whether this is the first time this element showed this way to this player (XP once)
     */
    public record Flame(String symbol, boolean named, boolean first) {}

    private final Map<String, Element> elements = new LinkedHashMap<>();

    public ElementChart(Collection<Element> els) {
        for (Element e : els) if (elements.put(e.symbol(), e) != null) throw new IllegalArgumentException("duplicate " + e.symbol());
    }

    public Collection<Element> elements() { return elements.values(); }

    public Optional<Element> element(String symbol) { return Optional.ofNullable(elements.get(symbol)); }

    public static boolean isolated(Progress p, String symbol) { return p.seen(ISOLATED + symbol); }

    public Square square(Progress p, String symbol) {
        if (isolated(p, symbol)) return Square.FILLED;
        Element e = elements.get(symbol);
        return e != null && e.fantasy() && p.seen(GLIMPSED + symbol) ? Square.GLIMPSED : Square.EMPTY;
    }

    /** Records a first isolation; true only the first time, which is when the square fills and XP is paid. */
    public boolean isolate(Progress p, String symbol) {
        if (!elements.containsKey(symbol) || isolated(p, symbol)) return false;
        p.first(ISOLATED + symbol);
        return true;
    }

    /**
     * The flame test on {@code symbol}'s dust or crystal: a real element, or a fantasy one already isolated, is named;
     * a fantasy element not yet isolated is glimpsed, which puts its question mark on the Chart.
     */
    public Optional<Flame> flame(Progress p, String symbol) {
        Element e = elements.get(symbol);
        if (e == null) return Optional.empty();
        boolean named = !e.fantasy() || isolated(p, symbol);
        String key = (named ? FLAMED : GLIMPSED) + symbol;
        boolean first = !p.seen(key);
        if (first) p.first(key);
        return Optional.of(new Flame(symbol, named, first));
    }

    /** Symbols isolated so far, in Chart order. */
    public List<String> isolatedSymbols(Progress p) {
        List<String> out = new ArrayList<>();
        for (String s : elements.keySet()) if (isolated(p, s)) out.add(s);
        return out;
    }

    /** Symbols glimpsed but not isolated, in Chart order. */
    public List<String> glimpsedSymbols(Progress p) {
        List<String> out = new ArrayList<>();
        for (String s : elements.keySet()) if (square(p, s) == Square.GLIMPSED) out.add(s);
        return out;
    }

    /**
     * Where brew-map fog clears for this player on every base map: the landing of each isolated element's salt,
     * fully ground from the centre. {@code landing} gives a salt ingredient's landing, or null when it isn't loaded.
     */
    public List<Vec2> fogPatches(Progress p, Function<String, Vec2> landing) {
        List<Vec2> out = new ArrayList<>();
        for (Element e : elements.values()) {
            if (e.salt() == null || !isolated(p, e.symbol())) continue;
            Vec2 at = landing.apply(e.salt());
            if (at != null) out.add(at);
        }
        return out;
    }
}
