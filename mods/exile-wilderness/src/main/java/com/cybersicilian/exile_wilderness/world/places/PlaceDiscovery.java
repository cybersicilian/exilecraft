package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.cybersicilian.exile_wilderness.geo.Landmass;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.Terrain;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.world.landform.LandformSite;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Stepping into a region, river or lake, onto an island or land of its own (an islet or bigger), climbing a peak or
 * walking onto a named landform (a tor, a crater lake: #1038) or into a named cave ({@link CaveDiscovery}) rings an arrival bell and records its name on the player ("exile_wilderness:places": key -> {name, kind, x, y, z,
 * day, in}, the same shape as the landmark record, for the map, the survey and the Ledger). Returning rings the same
 * bell (#518); the compass bar's location tag (a {@link PlaceSync} sent whenever the place or the nearby marks change)
 * always says where you are, the building and its owner first ({@link Buildings}), then a landmark or village, then a landform, then the region, or
 * the privileged place that stands for it ({@link PrivilegedPlaces}: the Grove of Einhar). A village is named from
 * the place it stands and recorded with the landmarks, so the map marks villages too.
 */
public final class PlaceDiscovery {
    public static final String KEY = "exile_wilderness:places";

    /** Where each player last was, so a name shows when it changes and not every check, and what they were last sent. */
    private record Here(Region.Key region, String held, long water, String land, String peak, String site, String cave,
                        PlaceSync sent) {
    }

    /** How far the compass bar marks discovered places, and how many at most. */
    private static final int MARK_RANGE = 1024;
    private static final int MARK_MAX = 24;
    /** How near a peak's top (in blocks, each way) counts as having climbed it. */
    private static final int PEAK_REACH = 24;
    /** How near water must be to be the water you are at: a quick crossing of a brook is still caught. */
    private static final int WET_REACH = 3;

    private static final Map<UUID, Here> HERE = new ConcurrentHashMap<>();

    private PlaceDiscovery() {
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        HERE.remove(event.getEntity().getUUID());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 10) {
            return;
        }
        Geography g = Places.of(player.serverLevel());
        Here was = HERE.getOrDefault(player.getUUID(), new Here(null, null, 0, null, null, null, null, PlaceSync.EMPTY));
        if (g == null) {
            PlaceSync.Building building = building(player); // out of the overworld the rest of the tag and the marks go
            PlaceSync sync = building.none() ? PlaceSync.EMPTY : new PlaceSync(building, "", "", "", "", List.of());
            if (!sync.equals(was.sent())) {
                PacketDistributor.sendToPlayer(player, sync);
                HERE.put(player.getUUID(), new Here(null, null, 0, null, null, null, null, sync));
            }
            return;
        }
        BlockPos pos = player.blockPosition();
        Region.Key regionKey = was.region();
        String regionName = was.sent().region();
        String peakKey = null;
        // A privileged place (the Grove of Einhar round the Foundry) stands where the region would: named, found and
        // credited in its stead; the generated region under it is neither (docs/grove-of-einhar.md).
        Optional<Privileged> held = PrivilegedPlaces.at(pos.getX(), pos.getZ());
        String heldKey = held.map(Privileged::owner).orElse(null);
        if (was.held() != null && !was.held().equals(heldKey)) {
            left(player, was.held());
        }
        if (held.isPresent()) {
            Privileged p = held.get();
            regionName = p.name();
            if (!heldKey.equals(was.held())) {
                arrive(player, heldKey, p.name(), p.recordKind(), new BlockPos(p.x(), pos.getY(), p.z()),
                        Component.literal(p.label()));
            }
        }
        Optional<Region> region = g.regionNow(pos.getX(), pos.getZ());
        if (region.isPresent()) {
            Region r = region.get();
            BlockPos wake = player.serverLevel().getSharedSpawnPos(); // its region trains nothing: known before any is credited
            if (held.isEmpty()) {
                regionName = r.title();
            }
            if (held.isEmpty() && !r.key().equals(was.region()) && g.keyNow(wake.getX(), wake.getZ()).isPresent()) {
                regionKey = r.key();
                arrive(player, "region:" + r.key().id(), r.title(), "region/" + r.kind().id,
                        new BlockPos(r.x(), pos.getY(), r.z()), Component.literal(withLevels(g, r)));
            }
            Region.Peak peak = r.peak();
            if (peak != null && Math.abs(pos.getX() - peak.x()) <= PEAK_REACH && Math.abs(pos.getZ() - peak.z()) <= PEAK_REACH) {
                peakKey = "peak:" + r.key().id();
                if (!peakKey.equals(was.peak())) { // on reaching the top, not every second spent on it
                    arrive(player, peakKey, peak.name(), "peak", new BlockPos(peak.x(), peak.y(), peak.z()),
                            Component.literal("Peak"));
                }
            }
        }
        // A river is traced off-thread; until it is known, keep what we last said rather than flicker.
        long waterId = was.water();
        String waterName = was.sent().water();
        Optional<WaterBody> water = g.waterNow(pos.getX(), pos.getZ()).filter(w -> wet(player, pos));
        if (water.isPresent()) {
            WaterBody w = water.get();
            waterName = w.title();
            if (w.id() != was.water()) {
                waterId = w.id();
                arrive(player, w.kind().id + ":" + w.id(), w.title(), w.kind().id, pos, Component.literal(w.kind().label));
            }
        } else if (g.ground(pos.getX(), pos.getZ()) != Terrain.Ground.RIVER) { // still water or the sea: unnamed, or quick
            waterName = ""; // off the water; its id is kept, so wading back across the same brook rings no bell
        }
        // An island or land: traced off-thread; kept while that runs, and while afloat (only landing finds one).
        String landKey = was.land();
        Optional<Landmass> land = g.landNow(pos.getX(), pos.getZ());
        if (land.isPresent()) {
            Landmass l = land.get();
            landKey = l.key();
            if (!l.key().equals(was.land()) && l.km2() >= g.config().land().discoverKm2()) {
                arrive(player, "land:" + l.key(), l.title(), "land/" + l.size().form(),
                        new BlockPos(l.x(), pos.getY(), l.z()), Component.literal(l.size().label()));
            }
        }
        // A named landform: found on stepping onto it (again: the bell), named once its region is known.
        LandformSite site = LandformSite.at(player.serverLevel(), pos);
        String siteName = site == null ? null : siteName(player, g, site);
        String siteKey = siteName == null ? null : site.key();
        if (siteKey != null && !siteKey.equals(was.site())) {
            arrive(player, siteKey, siteName, "site/" + site.kind(), new BlockPos(site.x(), site.y(), site.z()),
                    Component.translatable("exile_wilderness.site." + site.kind()));
        }
        // A named cave (CaveDiscovery): kept while underground, so stepping out to a tunnel and back rings no bell.
        boolean under = CaveDiscovery.underground(player.serverLevel(), pos);
        CaveDiscovery.Cave cave = under && siteKey == null ? CaveDiscovery.at(player.serverLevel(), g, pos) : null;
        String caveName = cave == null ? null : CaveDiscovery.name(player, g, cave);
        String caveKey = caveName != null ? cave.key() : under ? was.cave() : null;
        if (caveName != null && !caveKey.equals(was.cave())) {
            arrive(player, caveKey, caveName, "cave/" + cave.kind(), pos,
                    Component.translatable("exile_wilderness.cave." + cave.kind()));
        }
        village(player, g, pos);
        String innerKey = LandmarkDiscovery.keyHere(player);
        String inner = LandmarkDiscovery.nameHere(player, innerKey);
        if (inner == null && siteKey != null) { // a building stands nearer in than the land it is built on
            innerKey = siteKey;
            inner = siteName;
        } else if (inner == null && caveName != null) {
            innerKey = caveKey;
            inner = caveName;
        }
        String byKey = innerKey != null ? innerKey : heldKey != null ? heldKey
                : regionKey == null ? null : "region:" + regionKey.id();
        String by = byKey == null ? null : Discoveries.firstBy(player.server, byKey);
        PlaceSync sync = new PlaceSync(building(player), inner == null ? "" : inner, regionName, waterName,
                by == null ? "" : by, marks(player, pos));
        if (!sync.equals(was.sent())) {
            PacketDistributor.sendToPlayer(player, sync);
        }
        Here now = new Here(regionKey, heldKey, waterId, landKey, peakKey, siteKey, caveKey, sync);
        if (!now.equals(was)) {
            HERE.put(player.getUUID(), now);
        }
    }

    /**
     * Walking out of a privileged place plays its leaving scene, the first time only (the scene's {@code "seen": 0};
     * Scenes keeps who has seen it), once it is safe to take the view, looking away from the place's centre: out of
     * the Grove of Einhar, over the world ahead (Ian, 2026-12-03).
     */
    private static void left(ServerPlayer player, String owner) {
        for (Privileged p : PrivilegedPlaces.places()) {
            ResourceLocation scene = p.owner().equals(owner) && p.leaving() != null ? ResourceLocation.tryParse(p.leaving()) : null;
            if (scene != null && Scenes.exists(scene)) {
                Scenes.playWhenSafe(player, scene, at -> Scenes.Anchor.at(at.position(),
                        (float) Math.toDegrees(Math.atan2(p.x() + 0.5 - at.getX(), at.getZ() - p.z() - 0.5))), (at, played) -> {
                        });
            }
        }
    }

    private static PlaceSync.Building building(ServerPlayer player) {
        return Buildings.at(player).map(b -> new PlaceSync.Building(b.key(), b.what(), b.owner())).orElse(PlaceSync.Building.NONE);
    }

    /** A site's name: as the player first wrote it down, else drawn from its region (null while that is worked out). */
    /**
     * Whether real water is at hand: the player is in it, or open water (or ice) tops a column within WET_REACH, or
     * water runs within a few blocks of the player's height (a stream in a tunnel). The drainage plan's lakes are
     * known only cell by cell, so a dry crag in a lake's cell is not named for it.
     */
    private static boolean wet(ServerPlayer player, BlockPos pos) {
        if (player.isInWater()) {
            return true;
        }
        ServerLevel level = player.serverLevel();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dz = -WET_REACH; dz <= WET_REACH; dz++) {
            for (int dx = -WET_REACH; dx <= WET_REACH; dx++) {
                int x = pos.getX() + dx;
                int z = pos.getZ() + dz;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                BlockState s = level.getBlockState(m.set(x, top, z));
                if (s.getFluidState().is(FluidTags.WATER) || s.is(BlockTags.ICE)) {
                    return true;
                }
                for (int y = pos.getY() - 3; y <= pos.getY(); y++) {
                    if (level.getFluidState(m.set(x, y, z)).is(FluidTags.WATER)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static String siteName(ServerPlayer player, Geography g, LandformSite site) {
        CompoundTag known = player.getPersistentData().getCompound(KEY).getCompound(site.key());
        if (known.contains("name")) {
            return known.getString("name");
        }
        return g.regionNow(site.x(), site.z()).map(r -> g.siteName(site.kind(), site.x(), site.z(), r)).orElse(null);
    }

    /** The compass bar's marks: discovered villages and landmarks within range, nearest first, and the Foundry. */
    private static List<PlaceSync.Mark> marks(ServerPlayer player, BlockPos pos) {
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        List<PlaceSync.Mark> out = new ArrayList<>();
        // Navigation's flat bonus: up to twice as far (docs/progression/skills-niche-12.md).
        double range = MARK_RANGE * (1 + com.cybersicilian.exile_core.skills.ExileSkills.bonus(player, "navigation.distance_found_places"));
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            int x = e.getInt("x");
            int z = e.getInt("z");
            if (Math.abs(x - pos.getX()) <= range && Math.abs(z - pos.getZ()) <= range) {
                out.add(new PlaceSync.Mark("village".equals(e.getString("kind")) ? "village" : "landmark", x, z));
            }
        }
        out.sort(Comparator.comparingLong(m -> (long) (m.x() - pos.getX()) * (m.x() - pos.getX())
                + (long) (m.z() - pos.getZ()) * (m.z() - pos.getZ())));
        List<PlaceSync.Mark> marks = new ArrayList<>(out.subList(0, Math.min(MARK_MAX, out.size())));
        marks.add(new PlaceSync.Mark("foundry", 0, 0)); // the Sunken Foundry, which everything points toward
        return List.copyOf(marks);
    }

    /** First time: a record, the bell and the credit. Again: the bell (the location tag already says where). */
    private static void arrive(ServerPlayer player, String key, String name, String kind, BlockPos at, Component label) {
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (all.contains(key)) {
            LandmarkDiscovery.announce(player, name, label); // #518: coming back rings the same bell
            return;
        }
        CompoundTag entry = new CompoundTag();
        entry.putString("name", name);
        String group = group(kind);
        String in = area(group) ? null : LandmarkDiscovery.regionOf(player, at);
        if (in != null) {
            entry.putString("in", in);
        }
        entry.putString("kind", kind);
        entry.putInt("x", at.getX());
        entry.putInt("y", at.getY());
        entry.putInt("z", at.getZ());
        entry.putLong("day", player.level().getDayTime() / 24000L);
        all.put(key, entry);
        player.getPersistentData().put(KEY, all);
        LandmarkDiscovery.announce(player, name, Discoveries.credit(player, key, group, at, label));
        ExileWilderness.LOGGER.info("Places: {} found {} ({}) at {}", player.getGameProfile().getName(), name, kind, at.toShortString());
    }

    /** Whether a group of places is an area other places lie in: a region, or a privileged place standing for one. */
    static boolean area(String group) {
        return group.equals("region") || group.equals(Privileged.GROUP);
    }

    /** What kind of place a record's kind is, for its credit and XP: "region/fells" is a region, "site/tor" a site. */
    static String group(String kind) {
        int slash = kind.indexOf('/');
        return slash < 0 ? kind : kind.substring(0, slash);
    }

    /** A vanilla village: named once from its site, off the server thread, then announced like a landmark. */
    private static void village(ServerPlayer player, Geography g, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        if (!start.isValid()) {
            return;
        }
        String key = "village@" + start.getChunkPos().toLong();
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        if (all.contains(key)) {
            return;
        }
        BlockPos at = start.getChunkPos().getMiddleBlockPosition(pos.getY());
        // The same names a town founded here takes (Places.settlementNames), worked out once off the server thread.
        List<String> names = g.settlementNamesNow(at.getX(), at.getZ());
        String name = names.isEmpty() ? null : names.get(0);
        if (name == null) {
            return; // still working it out; the next check announces it
        }
        LandmarkDiscovery.record(player, all, key, name, "village", at);
        LandmarkDiscovery.announce(player, name, Discoveries.credit(player, key, "village", at, Component.literal("Village")));
        ExileWilderness.LOGGER.info("Places: {} found the village {} at {}", player.getGameProfile().getName(), name, at.toShortString());
    }

    /** What a region is and the character levels it is meant for: "Fells, levels 60 to 180". */
    private static String withLevels(Geography g, Region r) {
        var band = Places.levels(g.regions().cells().ringName(r.key().ring()));
        return r.kind().label + (band == null ? "" : ", " + band.text());
    }
}
