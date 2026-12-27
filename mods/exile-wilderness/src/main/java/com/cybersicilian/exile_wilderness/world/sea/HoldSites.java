package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile.rules.sea.HoldSite;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One site saved in the Fathom before its structure placement is consulted. */
public final class HoldSites extends SavedData {
    private static final Factory<HoldSites> FACTORY = new Factory<>(HoldSites::new, HoldSites::load, null);
    private static volatile @Nullable HoldSite.Site current;
    private @Nullable HoldSite.Site site;

    private HoldSites() {}

    public static Optional<HoldSite.Site> site() { return Optional.ofNullable(current); }

    public static void install(ServerLevel level) {
        current = null;
        com.cybersicilian.exile.rules.sea.HoldReservation.clear();
        if (!Fathom.is(level) || !SeaDeeps.fathomOpen()) return;
        HoldSites saved = level.getDataStorage().computeIfAbsent(FACTORY, "exile_fathom_throne_hold");
        if (saved.site == null) {
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            saved.site = HoldSite.choose(level.getSeed(), (x, z) -> SeaDeeps.share(x, z) >= Zones.OPEN
                    ? generator.getFirstOccupiedHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                            level, random) : Double.NaN).orElse(null);
            if (saved.site == null) {
                ExileWilderness.LOGGER.warn("Throne Hold: no viable basin in the survey; no capital placed.");
                return;
            }
            saved.setDirty();
        }
        current = saved.site;
        com.cybersicilian.exile.rules.sea.HoldReservation.set(saved.site);
    }

    public static void clear() { current = null; com.cybersicilian.exile.rules.sea.HoldReservation.clear(); }

    private static HoldSites load(CompoundTag tag, HolderLookup.Provider registries) {
        HoldSites saved = new HoldSites();
        int[] v = tag.getIntArray("site");
        if (v.length == 3) saved.site = new HoldSite.Site(v[0], v[1], v[2]);
        return saved;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (site != null) tag.putIntArray("site", new int[] {site.x(), site.z(), site.floor()});
        return tag;
    }
}
