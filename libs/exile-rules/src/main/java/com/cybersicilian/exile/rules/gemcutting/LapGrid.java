package com.cybersicilian.exile.rules.gemcutting;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import java.util.Locale;
import java.util.Optional;

/**
 * Cutting a gem on the lapidary wheel (#683, docs/gemcutting-and-jewelry.md § "The lapidary wheel"), as a pure rule.
 * The rough stone lies on the lap as a disc of {@link PixelMask} cells, the stone's 16x16 face. The pattern chalked on
 * it comes from the stone's purity and the mineral's cut style, never from a choice ({@link Cut#of}). Each use grinds
 * one cell:
 * <ul>
 *   <li>a cell of {@link Work#waste} (outside the girdle, or on a facet line) comes off as it should;</li>
 *   <li>a cell of the gem's {@link Work#body} is <b>lost</b>: it is gone from the cut gem, shown the way a carved part
 *       shows its tears; {@link #DROP_AT} lost cells cut the stone smaller, a purity lower;</li>
 *   <li>a cell of the {@link Work#heart} shatters the stone into gem dust ({@link KnapGrid.Outcome#RUINED}).</li>
 * </ul>
 * The gem is done when no waste is left ({@link Work#done}); {@link #finish} gives its purity and grade. Upgrading a
 * cut gem on the wheel lays the next purity's pattern over it ({@link Work#lay} with {@link Purity#higher}).
 */
public final class LapGrid {
    /** Lost cells that cut the stone a purity smaller. */
    public static final int DROP_AT = 3;
    /** The rough stone's radius in cells, from the face's centre. */
    static final double STONE_RADIUS = 7.5;

    /** Apotheosis 8's gem purities, lowest first; {@link #id} is Apotheosis's own name. */
    public enum Purity {
        CRACKED, CHIPPED, FLAWED, NORMAL, FLAWLESS, PERFECT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Purity> byId(String id) {
            for (Purity p : values()) {
                if (p.id().equals(id)) {
                    return Optional.of(p);
                }
            }
            return Optional.empty();
        }

        /** One purity down; cracked stays cracked. */
        public Purity lower() {
            return this == CRACKED ? CRACKED : values()[ordinal() - 1];
        }

        /** One purity up; perfect stays perfect. */
        public Purity higher() {
            return this == PERFECT ? PERFECT : values()[ordinal() + 1];
        }
    }

    /** How a mineral is cut (the roster's {@code cut} in docs/progression/gems.json). */
    public enum Style {
        /** Faceted by purity: transparent stones. */
        FACET,
        /** A dome at every purity, more cells as it rises: opaque stones and ones with a play of light. */
        CABOCHON,
        /** Drilled, not cut: one use sets it (pearl). */
        WHOLE;

        public static Optional<Style> byId(String id) {
            for (Style s : values()) {
                if (s.name().toLowerCase(Locale.ROOT).equals(id)) {
                    return Optional.of(s);
                }
            }
            return Optional.empty();
        }
    }

    /** The pattern chalked on the stone. */
    public enum Cut {
        CABOCHON, TABLE, STEP, ROSE, BRILLIANT, DRILLED;

        /** The pattern a stone of this purity and style takes: the stone says what it can become. */
        public static Cut of(Purity purity, Style style) {
            return switch (style) {
                case WHOLE -> DRILLED;
                case CABOCHON -> CABOCHON;
                case FACET -> switch (purity) {
                    case CRACKED, CHIPPED -> CABOCHON;
                    case FLAWED -> TABLE;
                    case NORMAL -> STEP;
                    case FLAWLESS -> ROSE;
                    case PERFECT -> BRILLIANT;
                };
            };
        }
    }

    /**
     * A stone on the lap: its purity and pattern, the cells the cut gem keeps ({@code body}), the cells to grind
     * ({@code waste}), the cells that shatter it ({@code heart}) and what is left of it ({@code stone}).
     */
    public record Work(Purity purity, Cut cut, PixelMask body, PixelMask waste, PixelMask heart, PixelMask stone) {
        /** A rough stone (or a cut gem being upgraded) laid with the pattern its purity and style give. */
        public static Work lay(Purity purity, Style style) {
            Cut cut = Cut.of(purity, style);
            PixelMask stone = LapGrid.stone();
            PixelMask body = LapGrid.body(cut, purity);
            PixelMask heart = cut == Cut.DRILLED ? PixelMask.EMPTY : LapGrid.heart();
            return new Work(purity, cut, body, stone.andNot(body), heart, stone);
        }

        /** The gem's cells ground away: what the cut gem shows as lost. */
        public PixelMask lost() {
            return body.andNot(stone);
        }

        /** Waste still to grind. */
        public PixelMask left() {
            return stone.and(waste);
        }

        public boolean done() {
            return left().isEmpty();
        }
    }

    /** What one grind did, and the work after it. */
    public record Grind(KnapGrid.Outcome outcome, Work work, boolean lost) {
    }

    /** A finished gem: its purity (a step lower when too much was lost) and its cut grade. */
    public record Finish(Purity purity, ForgeQuality grade, boolean dropped) {
    }

    private LapGrid() {
    }

    /**
     * A novice can follow every chalk line exactly. Practice gives a little leeway at its edge, up to a
     * third of a cell. Never redirect a hit through the heart, off the stone or onto an already cut cell.
     */
    public static PixelMask.Hit aim(Work w, PixelMask.Hit hit, int level) {
        if (!w.stone().has(hit.x(), hit.y()) || w.heart().has(hit.x(), hit.y())) return hit;
        double practice = Math.clamp(level - 1, 0, XpCurve.MAX_LEVEL - 1) / (XpCurve.MAX_LEVEL - 1.0);
        return hit.near(w.left(), practice / 3);
    }

    /** Grinds the cell at (x, y), sprite column and row. */
    public static Grind grind(Work w, int x, int y) {
        if (!w.stone().has(x, y)) {
            return new Grind(KnapGrid.Outcome.EMPTY, w, false);
        }
        Work after = new Work(w.purity(), w.cut(), w.body(), w.waste(), w.heart(), w.stone().without(x, y));
        if (w.heart().has(x, y)) {
            return new Grind(KnapGrid.Outcome.RUINED, after, true);
        }
        boolean lost = w.body().has(x, y);
        return new Grind(after.done() ? KnapGrid.Outcome.DONE : KnapGrid.Outcome.CHIPPED, after, lost);
    }

    /**
     * The finished gem. {@link #DROP_AT} or more lost cells cut it a purity smaller (a cracked stone has nothing
     * smaller: it is dust, empty). Grade: nothing lost {@link ForgeQuality#SUPERIOR} (or {@link ForgeQuality#MASTERWORK}
     * when the cutter's masterwork chance came up), one lost {@link ForgeQuality#FINE}, two {@link ForgeQuality#PLAIN},
     * cut smaller {@link ForgeQuality#ROUGH}.
     */
    public static Optional<Finish> finish(Work w, boolean masterwork) {
        int lost = w.lost().count();
        if (lost >= DROP_AT) {
            return w.purity() == Purity.CRACKED ? Optional.empty()
                    : Optional.of(new Finish(w.purity().lower(), ForgeQuality.ROUGH, true));
        }
        ForgeQuality grade = switch (lost) {
            case 0 -> masterwork ? ForgeQuality.MASTERWORK : ForgeQuality.SUPERIOR;
            case 1 -> ForgeQuality.FINE;
            default -> ForgeQuality.PLAIN;
        };
        return Optional.of(new Finish(w.purity(), grade, false));
    }

    /** The rough stone: a disc filling the face. */
    public static PixelMask stone() {
        return where((dx, dy) -> dx * dx + dy * dy <= STONE_RADIUS * STONE_RADIUS);
    }

    /** The four centre cells: grinding one shatters the stone. */
    public static PixelMask heart() {
        return where((dx, dy) -> Math.abs(dx) < 1 && Math.abs(dy) < 1);
    }

    /** The cells the cut gem keeps: its girdle less its facet lines. */
    public static PixelMask body(Cut cut, Purity purity) {
        PixelMask girdle = switch (cut) {
            case CABOCHON -> where((dx, dy) -> dx * dx + dy * dy <= 5.5 * 5.5);
            case ROSE -> where((dx, dy) -> dx * dx + dy * dy <= 6 * 6);
            case TABLE, STEP, BRILLIANT -> where((dx, dy) -> Math.abs(dx) <= 5.5 && Math.abs(dy) <= 5.5
                    && Math.abs(dx) + Math.abs(dy) <= 8);
            case DRILLED -> stone();
        };
        return girdle.andNot(lines(cut, purity));
    }

    /** The facet lines ground into the gem's face. */
    static PixelMask lines(Cut cut, Purity purity) {
        return switch (cut) {
            // the dome: a ring per two purities above chipped, so a better stone takes more work
            case CABOCHON -> where((dx, dy) -> {
                double d = Math.sqrt(dx * dx + dy * dy);
                return purity.ordinal() >= Purity.FLAWED.ordinal() && d >= 3.5 && d < 4.5
                        || purity.ordinal() >= Purity.FLAWLESS.ordinal() && d >= 2.0 && d < 2.9;
            });
            case TABLE -> ring(2.5);
            case STEP -> ring(2.5).or(ring(4.5));
            case ROSE -> where((dx, dy) -> Math.abs(dx) == Math.abs(dy) && Math.abs(dx) >= 1.5
                    || Math.abs(dx) == 0.5 && Math.abs(dy) >= 1.5 || Math.abs(dy) == 0.5 && Math.abs(dx) >= 1.5);
            case BRILLIANT -> ring(2.5).or(ring(4.5)).or(where((dx, dy) -> Math.abs(dx) == Math.abs(dy) && Math.abs(dx) >= 3.5
                    || Math.abs(dx) == 0.5 && Math.abs(dy) >= 3.5 || Math.abs(dy) == 0.5 && Math.abs(dx) >= 3.5));
            case DRILLED -> where((dx, dy) -> dx == -0.5 && dy == -0.5);   // the hole: one cell
        };
    }

    /** A square of cells at this distance from the centre (the table's edge, a step). */
    private static PixelMask ring(double r) {
        return where((dx, dy) -> Math.max(Math.abs(dx), Math.abs(dy)) == r);
    }

    private interface Cell {
        boolean in(double dx, double dy);
    }

    /** Every cell whose centre, measured from the face's centre, passes. */
    private static PixelMask where(Cell cell) {
        PixelMask m = PixelMask.EMPTY;
        double c = PixelMask.SIZE / 2.0;
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (cell.in(x + 0.5 - c, y + 0.5 - c)) {
                    m = m.with(x, y);
                }
            }
        }
        return m;
    }
}
