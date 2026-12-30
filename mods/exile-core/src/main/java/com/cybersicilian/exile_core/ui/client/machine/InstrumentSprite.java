package com.cybersicilian.exile_core.ui.client.machine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

/** The cabinet uses a 528 × 330 drawing surface. All dies share one nearest-sampled sheet. */
enum InstrumentSprite {
    TITLE(152, 23), ANNUNCIATOR(168, 22), TAB(43, 23), DOWN(43, 23),
    BANK(92, 116), BRIDGE(217, 116), RACK(193, 116), STRIP(506, 56), LEDGER(94, 74),
    CASE(92, 114), MODEL(107, 114), PACK(301, 77), BELT(301, 33), TILE(32, 25), CHOSEN(32, 25),
    SOCKET(39, 39), TAG(69, 17), EMPTY(22, 22), LOCK(13, 14), MINUS(18, 14), PLUS(18, 14),
    SLIDE(38, 72), LEVER(49, 22), ARM(10, 41), KNOB(35, 35), NEEDLE_MARK(35, 35),
    CLIP(10, 6), OFF(24, 24), READY(24, 24), FAULT(24, 24), IDLING(24, 24),
    PORCELAIN(30, 25), THROW(14, 25), SIGNAL(16, 16), DARK(16, 16),
    KEY_BASE(35, 36), LOCATOR(29, 29), DIAL(106, 106), POINTER(50, 7), HUB(14, 14),
    SCALE(92, 16), PAPER(181, 70), PEN(17, 10), WIRE(22, 12), DRUM(17, 70),
    STOCK(97, 43), PIPE(38, 23), CHAMBER(84, 42), GLASS(54, 21), FIRE(54, 21),
    SCALE_BEAM(247, 20), BATTERY(151, 20), CURSOR(12, 19), CELL(8, 9), LINE(8, 9),
    BRIEF(306, 16), LINEAR(80, 17), SCALE_TICK(6, 6), SCREW(8, 8), HALO(32, 32),
    FRAME(165, 114), SIEVE(126, 48), STONE(101, 25), FLECK(4, 4), SHACKLE(7, 21),
    FLYWHEEL(54, 54), WOOD_HANDLE(38, 21), ROD(49, 9), TURN(21, 21), TRAY(123, 29),
    PISTON(51, 21), PLATEN(82, 24), AXLE(9, 54), SPROCKET(51, 51), FAN(53, 53),
    GLOBE(60, 70), COIL(28, 78), RAKE(72, 17), GATE(26, 49), LENS(45, 45),
    BELLOWS(58, 39), BLADE(61, 16), VIAL(20, 53), ANVIL(82, 29), HEAT(47, 16),
    WHEEL(61, 61), ARC(85, 18), GEM(13, 18), SPARK(9, 9), TOOTH(15, 23),
    RUNNER(41, 33), BELTING(148, 21), ROLLER(36, 36), VALVE(39, 36), WINDING(45, 35),
    BOOK(140, 39), NET(81, 38), REED(8, 44), BOLT(12, 12), WICK(20, 40),
    SAIL(56, 19), LOUVRE(85, 14), CANOPY(101, 26), EYELET(11, 50), FABRIC(85, 30),
    SHUTTLE(55, 16), CUT(20, 37), SEDIMENT(110, 10), AUGER(20, 48), BOILER(76, 49),
    SAW(56, 56), REAGENT(25, 32), REFLECTOR(63, 15);

    static final int DETAIL = 3, SIZE = 2048;
    final int width, height;
    int u, v;

    InstrumentSprite(int width, int height) {
        this.width = width;
        this.height = height;
    }

    static {
        pack(values(),s->s.width,s->s.height,(s,x,y)->{s.u=x;s.v=y;});
    }

    interface Position<T> { void at(T cut,int u,int v); }

    /** Stable shelf packing, in the runtime and the offline texture press. Two clear texels on every side. */
    static <T> void pack(T[] cuts,java.util.function.ToIntFunction<T> width,
                         java.util.function.ToIntFunction<T> height,Position<T> target) {
        Arrays.sort(cuts,Comparator.comparingInt(height).reversed());
        var shelves = new ArrayList<Shelf>();
        int next = 2;
        for (var cut : cuts) {
            int w = width.applyAsInt(cut) * DETAIL, h = height.applyAsInt(cut) * DETAIL;
            Shelf fit = null;
            for (var row : shelves) if (row.x + w + 2 <= SIZE) { fit = row; break; }
            if (fit == null) {
                fit = new Shelf(next);
                shelves.add(fit);
                next += h + 4;
                if (next - 2 > SIZE || w + 4 > SIZE) throw new ExceptionInInitializerError("Instrument sheet overflow at " + cut);
            }
            target.at(cut,fit.x,fit.y);
            fit.x += w + 4;
        }
    }

    private static final class Shelf {
        final int y;
        int x = 2;
        Shelf(int y) { this.y = y; }
    }
}
