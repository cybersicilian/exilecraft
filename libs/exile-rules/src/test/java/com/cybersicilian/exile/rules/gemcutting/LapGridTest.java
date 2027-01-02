package com.cybersicilian.exile.rules.gemcutting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gemcutting.LapGrid.Cut;
import com.cybersicilian.exile.rules.gemcutting.LapGrid.Purity;
import com.cybersicilian.exile.rules.gemcutting.LapGrid.Style;
import com.cybersicilian.exile.rules.gemcutting.LapGrid.Work;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import org.junit.jupiter.api.Test;

class LapGridTest {
    /** Grinds every waste cell, top-left first. */
    static LapGrid.Grind grindAll(Work w) {
        LapGrid.Grind g = new LapGrid.Grind(KnapGrid.Outcome.EMPTY, w, false);
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (g.work().left().has(x, y)) {
                    g = LapGrid.grind(g.work(), x, y);
                }
            }
        }
        return g;
    }

    @Test
    void thePatternComesFromThePurity() {
        assertEquals(Cut.CABOCHON, Cut.of(Purity.CHIPPED, Style.FACET));
        assertEquals(Cut.TABLE, Cut.of(Purity.FLAWED, Style.FACET));
        assertEquals(Cut.STEP, Cut.of(Purity.NORMAL, Style.FACET));
        assertEquals(Cut.ROSE, Cut.of(Purity.FLAWLESS, Style.FACET));
        assertEquals(Cut.BRILLIANT, Cut.of(Purity.PERFECT, Style.FACET));
        assertEquals(Cut.CABOCHON, Cut.of(Purity.PERFECT, Style.CABOCHON));
        assertEquals(Cut.DRILLED, Cut.of(Purity.NORMAL, Style.WHOLE));
    }

    @Test
    void everyPatternKeepsItsHeartAndWorksInsideTheStone() {
        for (Style s : Style.values()) {
            for (Purity p : Purity.values()) {
                Work w = Work.lay(p, s);
                assertTrue(w.waste().and(w.heart()).isEmpty(), s + " " + p + " grinds its heart");
                assertTrue(w.body().andNot(w.stone()).isEmpty(), s + " " + p + " keeps cells off the stone");
                assertFalse(w.done(), s + " " + p + " has nothing to grind");
                assertTrue(w.heart().andNot(w.body()).isEmpty(), s + " " + p + " heart outside the gem");
            }
        }
    }

    @Test
    void preciseHitsWorkAtEveryLevelOnEveryCut() {
        for (var style : Style.values()) for (var purity : Purity.values()) {
            for (int level : new int[]{1, 20, 44, 45, 99}) {
                Work w = Work.lay(purity, style);
                for (int y = 0; y < PixelMask.SIZE; y++) for (int x = 0; x < PixelMask.SIZE; x++) {
                    if (!w.left().has(x, y)) continue;
                    var hit = new PixelMask.Hit(x, y, 0.49, 0.49);
                    assertEquals(hit, LapGrid.aim(w, hit, level));
                    w = LapGrid.grind(w, x, y).work();
                }
                assertTrue(w.done());
                assertEquals(new LapGrid.Finish(purity, ForgeQuality.SUPERIOR, false),
                        LapGrid.finish(w, false).orElseThrow());
            }
        }
    }

    @Test
    void aSteadyHandCatchesNearMissesButCannotSaveADirectMissOrHitThroughTheHeart() {
        Work w = Work.lay(Purity.PERFECT, Style.FACET);
        int checked = 0;
        for (int y = 0; y < PixelMask.SIZE; y++) for (int x = 0; x < PixelMask.SIZE; x++) {
            for (int sign : new int[]{-1, 1}) {
                var edge = new PixelMask.Hit(x, y, sign * 0.30, 0);
                assertEquals(edge, LapGrid.aim(w, edge, 1));
                if (w.heart().has(x, y) || !w.stone().has(x, y)) {
                    assertEquals(edge, LapGrid.aim(w, edge, 99));
                    continue;
                }
                if (!w.body().has(x, y) || !w.left().has(x + sign, y)) continue;
                checked++;
                var centre = new PixelMask.Hit(x, y, 0, 0);
                assertEquals(centre, LapGrid.aim(w, centre, 99));
                assertEquals(edge, LapGrid.aim(w, edge, 45));
                var aimed = LapGrid.aim(w, edge, 99);
                assertEquals(x + sign, aimed.x());
                assertEquals(y, aimed.y());
                assertEquals(edge, LapGrid.aim(LapGrid.grind(w, aimed.x(), y).work(), edge, 99));
            }
        }
        assertTrue(checked > 0);
    }

    @Test
    void betterStonesTakeMoreWork() {
        int table = Work.lay(Purity.FLAWED, Style.FACET).waste().count();
        int step = Work.lay(Purity.NORMAL, Style.FACET).waste().count();
        int brilliant = Work.lay(Purity.PERFECT, Style.FACET).waste().count();
        assertTrue(table < step && step < brilliant, table + " " + step + " " + brilliant);
        int dome = Work.lay(Purity.CHIPPED, Style.CABOCHON).waste().count();
        int fineDome = Work.lay(Purity.FLAWLESS, Style.CABOCHON).waste().count();
        assertTrue(dome < fineDome);
        assertEquals(1, Work.lay(Purity.PERFECT, Style.WHOLE).waste().count());
    }

    @Test
    void aCleanCutKeepsItsPurity() {
        LapGrid.Grind g = grindAll(Work.lay(Purity.FLAWED, Style.FACET));
        assertEquals(KnapGrid.Outcome.DONE, g.outcome());
        LapGrid.Finish f = LapGrid.finish(g.work(), false).orElseThrow();
        assertEquals(Purity.FLAWED, f.purity());
        assertEquals(ForgeQuality.SUPERIOR, f.grade());
        assertEquals(ForgeQuality.MASTERWORK, LapGrid.finish(g.work(), true).orElseThrow().grade());
    }

    @Test
    void grindingPastTheLineCutsTheStoneSmaller() {
        Work w = Work.lay(Purity.NORMAL, Style.FACET);
        int ground = 0;
        for (int y = 0; y < PixelMask.SIZE && ground < LapGrid.DROP_AT; y++) {
            for (int x = 0; x < PixelMask.SIZE && ground < LapGrid.DROP_AT; x++) {
                if (w.body().has(x, y) && !w.heart().has(x, y)) {
                    LapGrid.Grind g = LapGrid.grind(w, x, y);
                    assertTrue(g.lost());
                    w = g.work();
                    ground++;
                }
            }
        }
        LapGrid.Grind g = grindAll(w);
        assertEquals(KnapGrid.Outcome.DONE, g.outcome());
        LapGrid.Finish f = LapGrid.finish(g.work(), true).orElseThrow();
        assertEquals(Purity.FLAWED, f.purity());
        assertTrue(f.dropped());
        assertEquals(ForgeQuality.ROUGH, f.grade());
    }

    @Test
    void oneLostCellIsFineAndACrackedStoneOverGroundIsDust() {
        Work w = Work.lay(Purity.CRACKED, Style.FACET);
        int[] cell = firstBodyCell(w);
        w = LapGrid.grind(w, cell[0], cell[1]).work();
        assertEquals(ForgeQuality.FINE, LapGrid.finish(grindAll(w).work(), false).orElseThrow().grade());
        for (int i = 1; i < LapGrid.DROP_AT; i++) {
            cell = firstBodyCell(w);
            w = LapGrid.grind(w, cell[0], cell[1]).work();
        }
        assertTrue(LapGrid.finish(grindAll(w).work(), false).isEmpty());
    }

    @Test
    void grindingThroughTheMiddleShatters() {
        Work w = Work.lay(Purity.PERFECT, Style.FACET);
        assertEquals(KnapGrid.Outcome.RUINED, LapGrid.grind(w, 7, 7).outcome());
        assertEquals(KnapGrid.Outcome.EMPTY, LapGrid.grind(w, 0, 0).outcome());
    }

    @Test
    void aPearlIsDrilledInOneUse() {
        Work w = Work.lay(Purity.FLAWED, Style.WHOLE);
        LapGrid.Grind g = LapGrid.grind(w, 7, 7);
        assertEquals(KnapGrid.Outcome.DONE, g.outcome());
        assertEquals(Purity.FLAWED, LapGrid.finish(g.work(), false).orElseThrow().purity());
    }

    @Test
    void purityIdsAreApotheosisOwn() {
        assertEquals("flawless", Purity.FLAWLESS.id());
        assertEquals(Purity.CHIPPED, Purity.byId("chipped").orElseThrow());
        assertEquals(Purity.PERFECT, Purity.PERFECT.higher());
        assertEquals(Purity.CRACKED, Purity.CRACKED.lower());
        assertEquals(Style.CABOCHON, Style.byId("cabochon").orElseThrow());
    }

    private static int[] firstBodyCell(Work w) {
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (w.body().has(x, y) && w.stone().has(x, y) && !w.heart().has(x, y)) {
                    return new int[]{x, y};
                }
            }
        }
        throw new AssertionError("no body cell left");
    }
}
