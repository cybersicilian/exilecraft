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
 * with no belts, as before. Runs on the server thread.
 */
public final class LineBelts {
    /** The stores a belt's lanes and drive may name, all of the line being handed; null where it has none. */
    public interface Stores {
        /** The store a place of the line gives {@code good} out of (a container, a machine's output, a producer). */
        @Nullable Integer from(GlobalPos place, ResourceLocation good);

        /** The store a place of the line takes {@code good} in at (a container, a machine's input, a consumer). */
        @Nullable Integer to(GlobalPos place, ResourceLocation good);

        /** The line's energy store for the power network at a place of the line. */
        @Nullable Integer energy(GlobalPos place);
    }

    /** Measures belts at hand-over and restores them at take-back. */
    public interface Gauge {
        /**
         * Adds the belts touching {@code places} to {@code line}, with their lanes and drives on {@code stores}. A belt
         * that is {@code loaded} runs where it is and is left out, as is one whose ends are not both the line's.
         */
        void measure(String lineId, List<GlobalPos> places, FactoryLine line, Stores stores, Predicate<GlobalPos> loaded);

        /** Puts each of {@code taken}'s belts' stacks back where they stand (none, for a lumen that went dark). */
        void restore(String lineId, FactoryLine taken);
    }

    private static @Nullable Gauge gauge;

    private LineBelts() {}

    /** Installs the gauge (null: lines go without belts). */
    public static void install(@Nullable Gauge g) {
        gauge = g;
    }

    static void measure(FactoryNetwork n, String lineId, List<GlobalPos> places, FactoryLine line, Predicate<GlobalPos> loaded) {
        Gauge g = gauge;
        if (g != null) g.measure(lineId, places, line, n.beltStores(line, places), loaded);
    }

    static void restore(String lineId, FactoryLine taken) {
        Gauge g = gauge;
        if (g != null && !taken.belts.isEmpty()) g.restore(lineId, taken);
    }
}
