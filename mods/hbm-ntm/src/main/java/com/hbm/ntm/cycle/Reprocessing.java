package com.hbm.ntm.cycle;

import com.hbm.ntm.rbmk.sim.RodSpec;
import java.util.List;

/**
 * PUREX's table (upstream {@code MachinePUREX} and {@code PUREXRecipes}, trimmed to the rods the pack keeps; plan § 2,
 * keep row 5): a spent RBMK rod dissolved in nitric acid gives back what is still worth having, and the rest is waste.
 * Pure Java, so the yields read and test on their own. Products are item ids, each with fallbacks: the first one
 * registered is made. Plutonium is the {@code #c:dusts/plutonium} member Almost Unified keeps (Oritech's dust, else
 * ChemLib's), so it merges with Oritech's and ChemLib's; uranium is the pack's {@code #c:ingots/uranium} (ChemLib's
 * ingot); neptunium and thorium are ChemLib's. With none of a product's mods loaded it is skipped; waste always comes.
 */
public final class Reprocessing {
    /** A rod is spent enough to reprocess once three quarters of it is burnt (upstream took only depleted rods). */
    public static final double SPENT_BELOW = 0.25;
    /** Nitric acid per rod. */
    public static final int ACID = 2;
    /** Ticks one rod takes. */
    public static final int TICKS = 400;
    /** FE drawn each working tick: 40,000 FE a rod, the alternator's grid at Act 8 (ladder Power 3). */
    public static final int FE_PER_TICK = 100;

    public static final List<String> URANIUM = List.of("chemlib:uranium_ingot"),
            PLUTONIUM = List.of("oritech:plutonium_dust", "chemlib:plutonium_dust"),
            NEPTUNIUM = List.of("chemlib:neptunium"), THORIUM = List.of("chemlib:thorium_ingot", "chemlib:thorium"),
            DEPLETED = List.of("hbm:depleted_uranium"), WASTE = List.of("hbm:nuclear_waste");

    /** One product: the item ids it may be, in order of preference, and how many. */
    public record Out(List<String> items, int count) {}

    private Reprocessing() {}

    /**
     * What one spent rod of {@code spec} gives. MEU: recovered uranium (about natural grade, the pile's fuel), the
     * plutonium-239 it bred, the neptunium-237 an outgasser turns into plutonium-238, and waste. ThMEU: its thorium
     * and uranium back. MOX: its plutonium is burnt, so only depleted uranium comes back. HEU-233 (bred from thorium,
     * #2775): recovered uranium and waste. Neutron sources and breeders are not reprocessed (empty): a breeder comes
     * out of the core as the fuel it bred.
     */
    public static List<Out> products(RodSpec spec) {
        return switch (spec) {
            case MEU -> List.of(new Out(URANIUM, 4), new Out(PLUTONIUM, 1), new Out(NEPTUNIUM, 1), new Out(WASTE, 2));
            case THMEU -> List.of(new Out(THORIUM, 2), new Out(URANIUM, 2), new Out(WASTE, 2));
            case MOX -> List.of(new Out(DEPLETED, 1), new Out(WASTE, 3));
            case HEU233 -> List.of(new Out(URANIUM, 2), new Out(WASTE, 2));
            case RA226BE, PO210BE, U238, TH232 -> List.of();
        };
    }

    /** Whether PUREX takes a rod of {@code spec} with {@code enrichment} (0 to 1) left. */
    public static boolean takes(RodSpec spec, double enrichment) {
        return !products(spec).isEmpty() && enrichment <= SPENT_BELOW;
    }
}
