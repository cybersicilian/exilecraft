package com.cybersicilian.exile_wilderness.world.cannon;

import com.cybersicilian.exile_core.world.structure.Descents;
import com.cybersicilian.exile_core.world.structure.KnownWays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * The Rising's overworld hatch as a way down a cavern town's guide can sell (#2772; docs/globe.md § The poles): kind
 * {@value #KIND}, standing on the tompion's dais at the foot of the Cannon's bore. The hatch opens from below first, so
 * it is told to Exile Core's {@link KnownWays} only when it first opens from above too: the Rising's crossing (#1576)
 * calls {@link #openedFromAbove} when someone first comes up through it. Until that crossing exists nothing calls it,
 * and no guide sells the hatch. Only touches Core where Core is loaded.
 */
public final class RisingWay {
    public static final String KIND = "rising";

    private RisingWay() {
    }

    /** Where the slip leads: on the dais over the hatch, in the bore's pool. */
    public static BlockPos dais() {
        return new BlockPos(CannonPlan.CENTRE_X, CannonPlan.POOL_TOP + 1, CannonPlan.CENTRE_Z);
    }

    /** The hatch now works both ways: guides may sell it. Safe to call more than once, from any thread. */
    public static void openedFromAbove() {
        if (ModList.get().isLoaded("exile_core")) Told.mark();
    }

    /** Holds the Core references, so this class loads without Exile Core. */
    private static final class Told {
        private Told() {
        }

        static void mark() {
            KnownWays.mark(new Descents.Way(KIND, Level.OVERWORLD.location(), dais()));
        }
    }
}
