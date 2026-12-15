package com.cybersicilian.exile_wilderness.city;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What the history left on a capital's seat (#3121), as the few set pieces a city shows for it: a ruined quarter where
 * the seat was razed or sacked, a memorial stone naming the dead, the house's crypt. {@link #NONE} in a world without
 * a history, where every pick here is empty and the city is laid exactly as its plan has it.
 *
 * <p>Pure: the picks read only the plan, so every chunk that lays a share of the city picks the same buildings and
 * the same cells.
 *
 * @param fate  whether the seat was razed, sacked, or neither
 * @param when  the season it fell in, as the Chronicle dates it; empty when it stands or the season is not kept
 * @param dead  those who died there, as the seat's account names them (the memorial's names)
 * @param house the seat's house, as its account names it; empty when it names none
 * @param crypt whether the house keeps a tomb on the seat's land
 */
public record CityHistory(Fate fate, String when, List<String> dead, String house, boolean crypt) {
    public enum Fate { NONE, SACKED, RAZED }

    public static final CityHistory NONE = new CityHistory(Fate.NONE, "", List.of(), "", false);

    /** Buildings a sack leaves in ruin, and a razing. */
    static final int SACKED_RUINS = 3, RAZED_RUINS = 8;
    /** How far a set piece keeps from the plaza's lamps and from the other set piece. */
    static final int CLEAR = 3, APART = 5;

    public CityHistory {
        fate = fate == null ? Fate.NONE : fate;
        when = when == null ? "" : when;
        dead = List.copyOf(dead);
        house = house == null ? "" : house;
    }

    /** True when the history left nothing to show. */
    public boolean none() {
        return fate == Fate.NONE && dead.isEmpty() && !crypt;
    }

    /**
     * The ruined quarter: in one quarter of the city (which one is the plan's seed's), its planned buildings from the
     * wall inward, never the seat and never a templated building (a template is its own piece and is laid whole).
     */
    public List<Building> ruined(CityPlan plan) {
        if (fate == Fate.NONE) return List.of();
        int q = (int) Math.floorMod(plan.seed() ^ 0x5CA4L, 4L);
        int sx = (q & 1) == 0 ? 1 : -1, sz = (q & 2) == 0 ? 1 : -1;
        List<Building> in = new ArrayList<>();
        for (Building b : plan.buildings()) {
            if (b.seat(plan.style()) || b.kind().templated()) continue;
            if (b.rect().cx() * sx > 0 && b.rect().cz() * sz > 0) in.add(b);
        }
        in.sort(Comparator.comparingInt((Building b) -> -(b.rect().cx() * b.rect().cx() + b.rect().cz() * b.rect().cz()))
                .thenComparingInt(Building::index));
        int most = fate == Fate.RAZED ? RAZED_RUINS : SACKED_RUINS;
        return List.copyOf(in.subList(0, Math.min(most, in.size())));
    }

    /**
     * Where the memorial stone stands: on the plaza, on the seat's centre line as far from its door as the plaza
     * reaches. Empty when there is nothing to remember or the plaza has no free cell.
     */
    public Optional<int[]> memorial(CityPlan plan) {
        if (fate == Fate.NONE && dead.isEmpty()) return Optional.empty();
        Rect seat = seat(plan);
        return free(plan).stream().max(Comparator.comparingInt((int[] c) -> -Math.abs(c[0] - seat.cx()))
                .thenComparingInt(c -> Math.abs(c[1] - seat.cz())).thenComparingInt(c -> c[1]).thenComparingInt(c -> c[0]));
    }

    /** Where the crypt's stair goes down: on the plaza, as far to the side of the memorial as the plaza reaches. */
    public Optional<int[]> cryptDoor(CityPlan plan) {
        if (!crypt) return Optional.empty();
        int cx = seat(plan).cx();
        Optional<int[]> stone = memorial(plan);
        return free(plan).stream()
                .filter(c -> stone.isEmpty() || Math.max(Math.abs(c[0] - stone.get()[0]), Math.abs(c[1] - stone.get()[1])) >= APART)
                .max(Comparator.comparingInt((int[] c) -> Math.abs(c[0] - cx))
                        .thenComparingInt(c -> c[1]).thenComparingInt(c -> c[0]));
    }

    /** The memorial's faces, four lines each: what it remembers, then the dead. */
    public List<List<String>> inscription() {
        List<List<String>> out = new ArrayList<>();
        String what = switch (fate) {
            case RAZED -> "the burning";
            case SACKED -> "the sack";
            case NONE -> "this place";
        };
        out.add(List.of("In memory of", dead.isEmpty() ? "those lost in" : "the dead of", what, when));
        for (int i = 0; i < dead.size(); i += 4) out.add(dead.subList(i, Math.min(dead.size(), i + 4)));
        return out;
    }

    private static Rect seat(CityPlan plan) {
        return plan.buildings().stream().filter(b -> b.seat(plan.style())).findFirst()
                .or(() -> plan.buildings().stream().findFirst()).map(Building::rect).orElse(new Rect(0, 0, 0, 0));
    }

    /** Plaza cells with plaza all round them and no street lamp or plaza feature within {@link #CLEAR}. */
    private static List<int[]> free(CityPlan plan) {
        CityGrid g = plan.grid();
        List<int[]> taken = new ArrayList<>(plan.lamps());
        if (!plan.buildings().isEmpty()) {   // the style's feature stands twice before the first building's door
            Rect r = plan.buildings().get(0).rect();
            int z = r.z1() + 1 + Math.max(2, plan.style().layout().plaza() / 2);
            taken.add(new int[] {r.x0() + 2, z});
            taken.add(new int[] {r.x1() - 2, z});
        }
        List<int[]> out = new ArrayList<>();
        for (int x = -g.r; x <= g.r; x++) {
            for (int z = -g.r; z <= g.r; z++) {
                if (!ringed(g, x, z)) continue;
                boolean lit = false;
                for (int[] l : taken) {
                    if (Math.max(Math.abs(l[0] - x), Math.abs(l[1] - z)) <= CLEAR) {
                        lit = true;
                        break;
                    }
                }
                if (!lit) out.add(new int[] {x, z});
            }
        }
        return out;
    }

    private static boolean ringed(CityGrid g, int x, int z) {
        int h = g.height(x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (g.get(x + dx, z + dz) != CityGrid.PLAZA || g.height(x + dx, z + dz) != h) return false;
            }
        }
        return true;
    }
}
