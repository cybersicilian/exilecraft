package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_core.world.gen.GradedSites;
import com.cybersicilian.exile_wilderness.world.globe.GlobeSpreadPlacement;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureSet.StructureSelectionEntry;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** One plan per dimension's filtered registry. Retain the registered entries,
 * including type-specific start factories, quest references and locate keys. */
public final class StructureStarts {
    private record Group(StructurePlacement placement, StartChoices<StructureSelectionEntry> choices) {
        Group(StructureSet set) {
            this(set.placement(),new StartChoices<>(set.structures(),StructureSelectionEntry::weight));
        }
    }

    // Dimensions share the server's template manager, including during prediction.
    private static volatile StructureTemplateManager active;
    private static final boolean NATIVE=Boolean.getBoolean("exile.wayworks.nativeStarts");

    public static void bind(ServerAboutToStartEvent event) {
        var server=event.getServer();
        var overworld=server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).getOrThrow(LevelStem.OVERWORLD);
        active=GradedSites.terraces(overworld.generator()) ? server.getStructureManager() : null;
    }

    public static void unbind(ServerStoppedEvent event) {
        if (active==event.getServer().getStructureManager()) active=null;
    }

    public static boolean enabled(ChunkGenerator generator, StructureTemplateManager templates) {
        return !NATIVE && (templates==active || GradedSites.terraces(generator));
    }

    private final List<Holder<StructureSet>> registry;
    private final long seed;
    private final StartIndex<Group> index;

    static boolean indexable(StructurePlacement placement) {
        return !Boolean.getBoolean("exile.wayworks.fullScan")
                && (placement.getClass()==RandomSpreadStructurePlacement.class || placement instanceof GlobeSpreadPlacement)
                && ((RandomSpreadStructurePlacement)placement).spacing()>1;
    }

    public StructureStarts(List<Holder<StructureSet>> registry,long seed) {
        this.registry=registry;
        this.seed=seed;
        var groups=registry.stream().map(holder->new Group(holder.value())).toList();
        index=new StartIndex<>(groups, group -> {
            if (!indexable(group.placement)) return null;
            var spread=(RandomSpreadStructurePlacement)group.placement;
            return new StartIndex.Rule() {
                public int spacing() { return spread.spacing(); }
                public long candidate(int x,int z) {
                    ChunkPos at=spread.getPotentialStructureChunk(seed,x,z);
                    return StartIndex.key(at.x,at.z);
                }
            };
        });
    }

    public boolean matches(List<Holder<StructureSet>> sets,long seed) {
        return registry==sets && this.seed==seed;
    }

    public void schedule(ChunkGeneratorStructureState state, ChunkPos at, Predicate<StructureSelectionEntry> existing,
                         Predicate<StructureSelectionEntry> build) {
        groups: for (var group : index.at(at.x,at.z)) {
            var entries=group.choices.entries;
            for (var entry : entries) if (existing.test(entry)) continue groups;
            // Even indexed groups must pass frequency, exclusion zones and provider-specific constraints.
            if (!group.placement.isStructureChunk(state,at.x,at.z)) continue;
            if (entries.size()==1) {
                build.test(entries.getFirst());
            } else {
                var random=new WorldgenRandom(new LegacyRandomSource(0L));
                random.setLargeFeatureSeed(seed,at.x,at.z);
                group.choices.select(random::nextInt,build);
            }
        }
    }
}
