package com.cybersicilian.exile_wilderness.world.wonder;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.thanok.ThanokCavern;
import com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan;
import com.cybersicilian.exile_wilderness.world.wonder.SiteSearch.Site;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Where this world's two wonders stand: the Mines of Thanok (#2267) and Olsyippius (#2265), one of each. Chosen from
 * the land when the overworld first loads ({@link SiteSearch}: a few hundred height reads, once) and kept with the
 * level, so a change to the terrain's noise never moves a wonder away from chunks already made. The overworld's rings
 * install it as they load, before any chunk generates; the placement ({@link WonderPlacement}), the cavern's density
 * ({@link ThanokCavern}) and the Welkin's crown all read the one answer.
 */
public final class WonderSites extends SavedData {
    static final String NAME = "exile_wilderness_wonders";
    private static final Factory<WonderSites> FACTORY = new Factory<>(WonderSites::new, WonderSites::load, null);
    private static volatile @Nullable WonderSites current;

    private @Nullable Site thanok;
    private @Nullable Site olsyippius;

    private WonderSites() {
    }

    /** The Mines of Thanok: the cavern's middle, and its height over {@link ThanokPlan#CENTRE_Y}. */
    public static Optional<Site> thanok() {
        WonderSites s = current;
        return s == null ? Optional.empty() : Optional.ofNullable(s.thanok);
    }

    /** Olsyippius: the stack's axis, and the sea floor at its foot. */
    public static Optional<Site> olsyippius() {
        WonderSites s = current;
        return s == null ? Optional.empty() : Optional.ofNullable(s.olsyippius);
    }

    /** A wonder's site by its id ("thanok", "olsyippius"). */
    public static Optional<Site> site(String wonder) {
        return switch (wonder) {
            case "thanok" -> thanok();
            case "olsyippius" -> olsyippius();
            default -> Optional.empty();
        };
    }

    /**
     * Survey the underlying terrain before any structure is placed. With Goety 3.2.3 an ordinary
     * height query can assemble an entire Wind Shrine for its blend (#3573, #3627). Use Goety's
     * own thread-local guard for this survey only. Read columns directly so unblended heights never
     * enter the shared base-height cache. Saved sites and ordinary terrain generation stay untouched.
     */
    private static SiteSearch.Ground survey(ServerLevel level, ChunkGenerator generator, RandomState random) {
        SiteSearch.Ground normal = (x, z) ->
                generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
        try {
            Class<?> blend = Class.forName("com.Vivideru.Goety.common.world.structures.WindShrineBlend");
            var suppress = blend.getMethod("suppress");
            var resume = blend.getMethod("resume");
            var floor = Heightmap.Types.OCEAN_FLOOR_WG.isOpaque();
            return (x, z) -> {
                try {
                    suppress.invoke(null);
                    try {
                        var column = generator.getBaseColumn(x, z, level, random);
                        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
                            if (floor.test(column.getBlock(y))) return y + 1;
                        }
                        return level.getMinBuildHeight();
                    } finally {
                        resume.invoke(null);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Goety terrain survey guard failed", e);
                }
            };
        } catch (ClassNotFoundException absent) {
            return normal;
        } catch (NoSuchMethodException changed) {
            ExileWilderness.LOGGER.warn("Unknown Wind Shrine API, using ordinary wonder heights", changed);
            return normal;
        }
    }

    /** Reads or chooses the sites as the overworld loads, and carves Thanok's cavern into its terrain. */
    public static void install(ServerLevel overworld) {
        ChunkGenerator generator = overworld.getChunkSource().getGenerator();
        if (!(generator instanceof NoiseBasedChunkGenerator)) {
            current = null;
            return; // a flat or debug world has no land to choose from
        }
        WonderSites sites = overworld.getDataStorage().computeIfAbsent(FACTORY, NAME);
        if (sites.thanok == null || sites.olsyippius == null) {
            RandomState random = overworld.getChunkSource().randomState();
            SiteSearch.Ground ground = survey(overworld, generator, random);
            long t0 = System.nanoTime();
            if (sites.thanok == null) {
                sites.thanok = SiteSearch.thanok(overworld.getSeed(), ground, ThanokPlan.RADIUS, ThanokPlan.CENTRE_Y,
                        ThanokPlan.FULL_HEIGHT, ThanokPlan.MIN_HEIGHT, ThanokPlan.SQUARENESS);
            }
            if (sites.olsyippius == null) {
                sites.olsyippius = SiteSearch.olsyippius(overworld.getSeed(), ground);
                if (!SiteSearch.atSea(sites.olsyippius)) {
                    ExileWilderness.LOGGER.warn("Olsyippius: no open water deep enough in the Frontier's ring; the stack "
                            + "stands at ({}, {}) on ground at y {}.", sites.olsyippius.x(), sites.olsyippius.z(), sites.olsyippius.level());
                }
            }
            sites.setDirty();
            ExileWilderness.LOGGER.info("The wonders' sites chosen in {} ms.", (System.nanoTime() - t0) / 1_000_000);
        }
        current = sites;
        ExileWilderness.LOGGER.info("The Mines of Thanok lie under ({}, {}), the cavern {} high; Olsyippius stands at ({}, {}).",
                sites.thanok.x(), sites.thanok.z(), sites.thanok.level(), sites.olsyippius.x(), sites.olsyippius.z());
        ThanokCavern.install(overworld, sites.thanok);
    }

    /**
     * Cuts Thanok's cavern again if a later wiring of the overworld's noise took it out (#3460). The rings install
     * the sites and the cut as the overworld loads, but the Welkin's layer listens to the same load after them and,
     * when the Boundary Seas did not wire the overworld, gives it a fresh router: the cut would be gone and the five
     * structures would stand in solid rock. Called after that wiring; nothing when the cut still stands or the world
     * has no sites.
     */
    public static void carve(ServerLevel overworld) {
        WonderSites s = current;
        if (s != null && s.thanok != null) {
            ThanokCavern.install(overworld, s.thanok);
        }
    }

    public static void onServerStopped() {
        current = null;
    }

    private static WonderSites load(CompoundTag tag, HolderLookup.Provider registries) {
        WonderSites s = new WonderSites();
        s.thanok = read(tag, "thanok");
        s.olsyippius = read(tag, "olsyippius");
        return s;
    }

    private static @Nullable Site read(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        int[] v = tag.getIntArray(key);
        return v.length == 3 ? new Site(v[0], v[1], v[2]) : null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (thanok != null) {
            tag.putIntArray("thanok", new int[] {thanok.x(), thanok.z(), thanok.level()});
        }
        if (olsyippius != null) {
            tag.putIntArray("olsyippius", new int[] {olsyippius.x(), olsyippius.z(), olsyippius.level()});
        }
        return tag;
    }
}
