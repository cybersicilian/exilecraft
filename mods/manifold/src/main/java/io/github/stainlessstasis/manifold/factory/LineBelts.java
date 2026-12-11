package io.github.stainlessstasis.manifold.factory;

import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Other mods' belts in a line handed over (#2400, #2369). Manifold knows nothing of them; a {@link Gauge} installed by
 * whoever does (Exile's Create bridge) adds the belts touching a line to its data as the line is handed to the keeper
 * ({@link FactoryLine#belts}), and puts their cargo back from the line the keeper returns. Without a gauge a line goes
 * with no belts, as before. A gauge also names the belts that join two places ({@link #links}, #2626), so the lines
 * at their two ends are one line, handed and taken back together. Runs on the server thread.
 */
public final class LineBelts {
    /** The prefix of a fluid's good in a line's stores ({@code fluid:<id>}), so it never meets an item of the same id (#3366). */
    public static final String FLUID = "fluid:";

    /** The stores a belt's lanes and drive may name, all of the line being handed; null where it has none. */
    public interface Stores {
        /** The store a place of the line gives {@code good} out of (a container, a machine's output, a producer). */
        @Nullable Integer from(GlobalPos place, ResourceLocation good);

        /** The store a place of the line takes {@code good} in at (a container, a machine's input, a consumer). */
        @Nullable Integer to(GlobalPos place, ResourceLocation good);

        /** The line's energy store for the power network at a place of the line. */
        @Nullable Integer energy(GlobalPos place);

        /** The good a place of the line gives out (a producer's, a machine's first output, what a container holds), for an empty belt (#2626). */
        default @Nullable ResourceLocation good(GlobalPos place) { return null; }

        /** The store a place of the line gives {@code fluid} out of (a container's tank holding it, #3366). */
        default @Nullable Integer fromFluid(GlobalPos place, ResourceLocation fluid) { return null; }

        /** The store a place of the line takes {@code fluid} in at (a container's tank with room for it, #3366). */
        default @Nullable Integer toFluid(GlobalPos place, ResourceLocation fluid) { return null; }
    }

    /** A belt joining two ends: the places beside its head and beside its tail, nearest first (#2626). */
    public record Link(List<GlobalPos> head, List<GlobalPos> tail) {}

    /** Measures belts at hand-over and restores them at take-back. */
    public interface Gauge {
        /**
         * Adds the belts touching {@code places} to {@code line}, with their lanes and drives on {@code stores}. A belt
         * that is {@code loaded} runs where it is and is left out, as is one whose ends are not both the line's.
         */
        void measure(String lineId, List<GlobalPos> places, FactoryLine line, Stores stores, Predicate<GlobalPos> loaded);

        /** Puts each of {@code taken}'s belts' stacks back where they stand (none, for a lumen that went dark). */
        void restore(String lineId, FactoryLine taken);

        /** The keeper never held the line (refused, or absent at a take): its belts run here again as they stood. */
        default void release(String lineId) {}

        /** Every belt the gauge knows, loaded or not, as the two ends it joins; the network unions their lines. */
        default List<Link> links() { return List.of(); }
    }

    private static @Nullable Gauge gauge;

    private LineBelts() {}

    /** Installs the gauge (null: lines go without belts). */
    public static void install(@Nullable Gauge g) {
        gauge = g;
    }

    /** The belts joining places, from the gauge (none without one). */
    static List<Link> links() {
        Gauge g = gauge;
        return g == null ? List.of() : g.links();
    }

    static void measure(FactoryNetwork n, String lineId, List<GlobalPos> places, FactoryLine line, Predicate<GlobalPos> loaded) {
        Gauge g = gauge;
        if (g != null) g.measure(lineId, places, line, n.beltStores(line, places), loaded);
    }

    static void release(String lineId) {
        Gauge g = gauge;
        if (g != null) g.release(lineId);
    }

    static void restore(String lineId, FactoryLine taken) {
        Gauge g = gauge;
        if (g == null) return;
        if (taken.belts.isEmpty()) g.release(lineId); // none came back: any it held run on as they stood
        else g.restore(lineId, taken);
    }
}
