package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.world.globe.GlobeSpreadPlacement;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** One registry snapshot per Wayworks generator. Keep each set whole (including
 * weights, exclusions and the registered builders used by quests and maps). */
final class StructureStarts {
    final List<Holder<StructureSet>> registry;
    final long seed;
    final StartIndex<Holder<StructureSet>> index;

    static boolean indexable(net.minecraft.world.level.levelgen.structure.placement.StructurePlacement placement) {
        return !Boolean.getBoolean("exile.wayworks.fullScan")
                && (placement.getClass()==RandomSpreadStructurePlacement.class || placement instanceof GlobeSpreadPlacement)
                && ((RandomSpreadStructurePlacement)placement).spacing()>1;
    }

    StructureStarts(List<Holder<StructureSet>> registry,long seed) {
        this.registry=registry;
        this.seed=seed;
        index=new StartIndex<>(registry, holder -> {
            var p=holder.value().placement();
            // Other subclasses may place more than once per cell or inspect the
            // surrounding world. The pack's globe spread only thins vanilla starts.
            if (!indexable(p)) return null;
            var spread=(RandomSpreadStructurePlacement)p;
            return new StartIndex.Rule() {
                public int spacing() { return spread.spacing(); }
                public long candidate(int x,int z) {
                    ChunkPos at=spread.getPotentialStructureChunk(seed,x,z);
                    return StartIndex.key(at.x,at.z);
                }
            };
        });
    }
}
