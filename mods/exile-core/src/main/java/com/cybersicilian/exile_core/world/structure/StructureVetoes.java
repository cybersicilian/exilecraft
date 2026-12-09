package com.cybersicilian.exile_core.world.structure;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * The one place a mod says "no structure of this kind may start in this chunk". Each veto is asked by chunk generation
 * (StructureVetoMixin, before a start is tried), by the structure searches (/locate, explorer maps:
 * StructureVetoCheckMixin) and by anything that forecasts starts without generating them (Exile Wilderness's world
 * map). A mod that can't depend on another registers its rule here instead of mixing in a copy of the same hooks, so
 * every asker sees every rule (#1683). Vetoes are asked off the game thread, so each must be thread-safe and cheap.
 */
public final class StructureVetoes {
    /** Whether a structure may not start in a chunk of this generator's level. */
    @FunctionalInterface
    public interface Veto {
        boolean refuses(ChunkGenerator generator, Holder<Structure> structure, ChunkPos chunk);
    }

    private static final List<Veto> VETOES = new CopyOnWriteArrayList<>();

    private StructureVetoes() {
    }

    /** Adds a rule, once, from a mod's constructor. */
    public static void register(Veto veto) {
        VETOES.add(veto);
    }

    /** True when any registered rule refuses this start. */
    public static boolean refuses(ChunkGenerator generator, Holder<Structure> structure, ChunkPos chunk) {
        for (Veto veto : VETOES) {
            if (veto.refuses(generator, structure, chunk)) {
                return true;
            }
        }
        return false;
    }
}
