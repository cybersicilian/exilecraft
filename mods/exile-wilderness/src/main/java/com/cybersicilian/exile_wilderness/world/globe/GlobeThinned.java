package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Overworld structure sets thinned on the ball whatever their placement type (#1628): the sets in the structure_set
 * tag {@code #exile_wilderness:thinned_on_the_ball}, written by tools/worldgen/structure_spread.py. They are the sets
 * {@link GlobeSpreadPlacement} can't take: another mod's placement type (Moogs' {@code advanced_random_spread},
 * YUNG's, Goety's, Supplementaries'), or a vanilla spread whose override another generator writes. Each candidate
 * chunk is kept with probability k ({@link GlobeDensity#keep}), as globe_spread keeps one, so the set stands as thick
 * per area of ball from the Wake to the Outlands while its placement is left untouched.
 *
 * <p>The keep is asked in {@code StructurePlacement.applyAdditionalChunkRestrictions} (GlobeThinnedMixin), which
 * generation (through {@code isStructureChunk}, which those mods' overrides all pass to), the structure check behind
 * /locate and explorer maps, and the world map's forecast ask. The placements are found by identity when the server
 * is about to start (the tag is bound by then and worldgen registries never reload), so the check costs one lookup.
 */
public final class GlobeThinned {
    public static final TagKey<StructureSet> TAG =
            TagKey.create(Registries.STRUCTURE_SET, ExileWilderness.id("thinned_on_the_ball"));

    private static volatile Set<StructurePlacement> placements = Set.of();

    private GlobeThinned() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(GlobeThinned::onAboutToStart);
        NeoForge.EVENT_BUS.addListener(GlobeThinned::onStopped);
    }

    private static void onAboutToStart(ServerAboutToStartEvent event) {
        Set<StructurePlacement> found = Collections.newSetFromMap(new IdentityHashMap<>());
        event.getServer().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getTagOrEmpty(TAG)
                .forEach(set -> found.add(set.value().placement()));
        placements = Collections.unmodifiableSet(found);
        ExileWilderness.LOGGER.info("Globe: {} structure sets on other placement types thinned on the ball ({}).",
                found.size(), TAG.location());
    }

    private static void onStopped(ServerStoppedEvent event) {
        placements = Set.of();
    }

    /**
     * Whether a candidate chunk of this placement stays: always, unless the placement is a tagged set's, which keeps it
     * with probability k on the overworld's sphere.
     */
    public static boolean keep(StructurePlacement placement, int salt, int cx, int cz, long seed) {
        Set<StructurePlacement> thinned = placements;
        return thinned.isEmpty() || !thinned.contains(placement)
                || GlobeDensity.keep(seed, salt, cx, cz, Globes.radius(Level.OVERWORLD))
                && Seeded.unit(Seeded.mix(Seeded.hash(seed, cx, cz, salt), HALF)) < SHARE;
    }

    /**
     * Ian, 2026-12-10: "There are too many structures." A tagged set keeps this share of the candidates the ball keeps,
     * as structure_spread.py's SPARSER widens a globe_spread set's spacing: other mods' overworld sets stand at about
     * half their density.
     */
    static final double SHARE = 0.5;
    /** Mixed into the share's roll, so it never lines up with the ball's keep. */
    private static final int HALF = 0x5BA12E;
}
