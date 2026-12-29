package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_core.world.Towns;
import com.cybersicilian.exile_core.world.structure.WayIn;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.AreaLevels;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.cybersicilian.exile_wilderness.geo.Landmass;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.Terrain;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.world.landform.LandformSite;
import com.cybersicilian.exile_core.music.MusicSource;
import com.cybersicilian.exile_core.music.MusicLayer;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Stepping into a region, river or lake, onto an island or land of its own (an islet or bigger), climbing a peak or
 * walking onto a named landform (a tor, a crater lake: #1038) rings an arrival bell and records its name on the player ("exile_wilderness:places": key -> {name, kind, x, y, z,
 * day, in}, the same shape as the landmark record, for the map, the survey and the Ledger). Returning rings the same
 * bell (#518); the compass bar's location tag (a {@link PlaceSync} sent whenever the place or the nearby marks change)
 * always says where you are, the building and its owner first ({@link Buildings}), then a landmark or village, then a landform, then the region, or
 * the privileged place that stands for it ({@link PrivilegedPlaces}: the Grove of Einhar). A village is named from
 * the place it stands and recorded with the landmarks, so the map marks villages too. Out of the overworld (no
 * geography) villages, landmarks and the compass marks still work, per dimension (#2760): a town there (the
 * Undergarden's) takes the name its town took and is marked at its hall ({@link Towns}).
 */
public final class PlaceDiscovery {
    public static final String KEY = "exile_wilderness:places";

    /** Where each player last was, so a name shows when it changes and not every check, and what they were last sent. */
    private record Here(Region.Key region, String held, long water, String land, String peak, String site, PlaceAlbum.Site photo, PlaceSync sent) {
    }

    /** How far the compass bar marks discovered places, and how many at most. */
    private static final int MARK_RANGE = 1024;
    private static final int MARK_MAX = 24;
    /** How near a peak's top (in blocks, each way) counts as having climbed it. */
    private static final int PEAK_REACH = 24;
    /** How near water must be to be the water you are at: a quick crossing of a brook is still caught. */
    private static final int WET_REACH = 3;

    private static final Map<UUID, Here> HERE = new ConcurrentHashMap<>();

    private static final MusicSource LANDMARK = new MusicSource(MusicLayer.PLACE, "exile_wilderness:landmark");

    static PlaceAlbum.Site photo(ServerPlayer player) {
        Here here = HERE.get(player.getUUID());
        if (here == null || here.photo() == null) return null;
        return here.photo().subject().dimension().equals(player.level().dimension().location().toString()) ? here.photo() : null;
    }

    private static void update(ServerPlayer player, Here was, Here now) {
        if (now.equals(was)) return;
        HERE.put(player.getUUID(), now);
        if (!java.util.Objects.equals(was.photo(), now.photo())) PhotoNetwork.arrived(player, now.photo());
    }

    /** Match the IDs used by PlaceMaps, including when the approach or crossing differs. */
    private static PlaceAlbum.Site subject(PlaceView view, String id) {
        return view == null || id == null ? null : new PlaceAlbum.Site(view, ExileWilderness.MODID + ":" + id);
    }

    private static String foundPhoto(ServerPlayer player, String key) {
        return key != null && Discoveries.firstBy(player.server, key) != null ? "found/" + key : null;
    }

    private static String landmark(ServerPlayer player) {
        String key = LandmarkDiscovery.keyHere(player);
        String kind = key == null ? "" : player.getPersistentData().getCompound(LandmarkDiscovery.KEY)
                .getCompound(key).getString("kind");
        LANDMARK.update(player, player.isSpectator() ? null : switch (kind) {
            case "tuning_tower" -> "S01";
            case "workshop_ruin" -> "S02";
            case "hollowed_watch" -> "T03";
            default -> null;
        });
        return key;
    }

    private PlaceDiscovery() {
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        HERE.remove(event.getEntity().getUUID());
        LANDMARK.forget(event.getEntity().getUUID());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Discoveries.visit(player);
        if (player.tickCount % 20 != 10) return;
        Geography g = Places.of(player.serverLevel());
        Here was = HERE.getOrDefault(player.getUUID(), new Here(null, null, 0, null, null, null, null, PlaceSync.EMPTY));
        if (g == null) {
            // Out of the overworld: no regions, waters or lands, but its villages and landmarks, and their marks (#2760).
            village(player, null, player.blockPosition());
            String innerKey = landmark(player);
            String inner = LandmarkDiscovery.nameHere(player, innerKey);
            String by = innerKey == null ? null : Discoveries.firstBy(player.server, innerKey);
            PlaceSync.Building building = building(player);
            List<PlaceSync.Mark> marks = marks(player, player.blockPosition());
            int[] foes = dimensionLevels(player.serverLevel());   // a dimension's own band (#2843)
            PlaceSync sync = building.none() && inner == null && marks.isEmpty() && foes[1] == 0 ? PlaceSync.EMPTY
                    : new PlaceSync(building, inner == null ? "" : inner, "", "", by == null ? "" : by, marks, foes[0], foes[1]);
            if (!sync.equals(was.sent())) {
                PacketDistributor.sendToPlayer(player, sync);
            }
            PlaceView view = PlaceView.of(player.level().dimension().location().toString(), sync);
            update(player, was, new Here(null, null, 0, null, null, null, subject(view, foundPhoto(player, innerKey)), sync));
            return;
        }
        BlockPos pos = player.blockPosition();
        Region.Key regionKey = was.region();
        String regionName = was.sent().region();
        // Kept until the region under you is known; none carried in from another dimension.
        int levelFrom = regionKey == null ? 0 : was.sent().levelFrom(), levelTo = regionKey == null ? 0 : was.sent().levelTo();
        String peakKey = null;
        String peakName = null;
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
            AreaLevels.Band band = Places.levels(g.regions().cells().ringName(r.key().ring()));
            levelFrom = band == null ? 0 : band.from();
            levelTo = band == null ? 0 : band.to();
            levels(player, "region:" + r.key().id(), band);
            BlockPos wake = player.serverLevel().getSharedSpawnPos(); // its region trains nothing: known before any is credited
            if (held.isEmpty()) {
                regionName = r.title();
            }
            if (held.isEmpty() && !r.key().equals(was.region()) && g.keyNow(wake.getX(), wake.getZ()).isPresent()) {
                regionKey = r.key();
                arrive(player, "region:" + r.key().id(), r.title(), "region/" + r.kind().id,
                        new BlockPos(r.x(), pos.getY(), r.z()), Component.literal(withLevels(g, r)));
                levels(player, "region:" + r.key().id(), band);
            }
            Region.Peak peak = r.peak();
            if (peak != null && Math.abs(pos.getX() - peak.x()) <= PEAK_REACH && Math.abs(pos.getZ() - peak.z()) <= PEAK_REACH) {
                peakName = peak.name();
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
        village(player, g, pos);
        String innerKey = landmark(player);
        String inner = LandmarkDiscovery.nameHere(player, innerKey);
        if (inner == null && siteKey != null) { // a building stands nearer in than the land it is built on
            innerKey = siteKey;
            inner = siteName;
        }
        String byKey = innerKey != null ? innerKey : heldKey != null ? heldKey
                : regionKey == null ? null : "region:" + regionKey.id();
        String by = byKey == null ? null : Discoveries.firstBy(player.server, byKey);
        PlaceSync sync = new PlaceSync(building(player), inner == null ? "" : inner, regionName, waterName,
                by == null ? "" : by, marks(player, pos), levelFrom, levelTo);
        if (!sync.equals(was.sent())) {
            PacketDistributor.sendToPlayer(player, sync);
        }
        String dimension = player.level().dimension().location().toString();
        PlaceView view = PlaceView.of(dimension, sync);
        String id = inner != null ? foundPhoto(player, innerKey)
                : !waterName.isBlank() ? "water/" + waterId
                : held.isPresent() ? "privileged/" + held.get().id()
                : regionKey == null ? null : "region/" + regionKey.id();
        // Peaks and islands have map labels of their own even though the HUD shows their region.
        if (inner == null && sync.building().none() && peakName != null) {
            view = new PlaceView(dimension, PlaceView.Kind.PEAK, peakName);
            id = "peak/" + region.get().key().id();
        } else if (inner == null && sync.building().none() && waterName.isBlank() && held.isEmpty() && land.isPresent()) {
            Landmass l = land.get();
            if (Math.abs(pos.getX() - l.x()) <= 32 && Math.abs(pos.getZ() - l.z()) <= 32) {
                view = new PlaceView(dimension, PlaceView.Kind.LAND, l.title());
                id = "land/" + l.key();
            }
        }
        update(player, was, new Here(regionKey, heldKey, waterId, landKey, peakKey, siteKey, subject(view, id), sync));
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

    /** The compass bar's marks: discovered villages and landmarks in this dimension within range, nearest first, and in the overworld the Foundry. */
    private static List<PlaceSync.Mark> marks(ServerPlayer player, BlockPos pos) {
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        List<PlaceSync.Mark> out = new ArrayList<>();
        // Navigation's flat bonus: up to twice as far (docs/progression/skills-niche-12.md).
        double range = MARK_RANGE * (1 + com.cybersicilian.exile_core.skills.ExileSkills.bonus(player, "navigation.distance_found_places"));
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            // Story objectives are private, temporary directions, never discovered landmarks.
            if (e.getBoolean("objective") || !LandmarkDiscovery.in(e, player.level().dimension())) {
                continue; // another dimension's place, in that dimension's own x and z (#2760)
            }
            int x = e.getInt("x");
            int z = e.getInt("z");
            if (Math.abs(x - pos.getX()) <= range && Math.abs(z - pos.getZ()) <= range) {
                out.add(new PlaceSync.Mark("village".equals(e.getString("kind")) ? "village" : "landmark", x, z));
            }
        }
        out.sort(Comparator.comparingLong(m -> (long) (m.x() - pos.getX()) * (m.x() - pos.getX())
                + (long) (m.z() - pos.getZ()) * (m.z() - pos.getZ())));
        List<PlaceSync.Mark> marks = new ArrayList<>(out.subList(0, Math.min(MARK_MAX, out.size())));
        if (player.level().dimension() == Level.OVERWORLD) {
            marks.add(new PlaceSync.Mark("foundry", 0, 0)); // the Sunken Foundry, which everything points toward
        }
        return List.copyOf(marks);
    }

    /** First time: a record, the bell and the credit. Again: the bell (the location tag already says where). */
    /**
     * Writes a region's recommended levels on its record ({@code lo}, {@code hi}; #2843), so the Ledger's place entry
     * shows them. A record kept from before gains them the next time its region is walked; nothing is written twice.
     */
    private static void levels(ServerPlayer player, String key, AreaLevels.Band band) {
        if (band == null) {
            return;
        }
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (!all.contains(key)) {
            return;
        }
        CompoundTag entry = all.getCompound(key);
        if (entry.getInt("lo") == band.from() && entry.getInt("hi") == band.to()) {
            return;
        }
        entry.putInt("lo", band.from());
        entry.putInt("hi", band.to());
        all.put(key, entry);
        player.getPersistentData().put(KEY, all);
    }

    /**
     * A dimension's recommended levels, {from, to}: its mob band from Exile Core's {@code exile/mob_levels}
     * (places.json, by act; #1825), or {0, 0} when it has none or Exile Core is not installed.
     */
    private static int[] dimensionLevels(ServerLevel level) {
        if (!net.neoforged.fml.ModList.get().isLoaded("exile_core")) {
            return new int[] {0, 0};
        }
        return CoreLevels.of(level.dimension().location().toString());
    }

    /** Held apart so Exile Core's classes load only when it is installed. */
    private static final class CoreLevels {
        static int[] of(String dimension) {
            return com.cybersicilian.exile_core.event.MobLevelTable.INSTANCE.bands().stream()
                    .filter(b -> b.scope() == com.cybersicilian.exile.rules.LevelBands.Scope.DIMENSION && b.key().equals(dimension))
                    .findFirst().map(b -> new int[] {b.min(), b.max()}).orElse(new int[] {0, 0});
        }
    }

    private static void arrive(ServerPlayer player, String key, String name, String kind, BlockPos at, Component label) {
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (LandmarkDiscovery.found(all, key)) {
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

    /**
     * A village ({@code #minecraft:village}, in any dimension): named once, then announced like a landmark. Where the
     * level has a geography (the overworld), from its site, off the server thread; where it has none (the
     * Undergarden), by the name its town took, marked at the town's hall ({@link Towns}, #2760), and not until the town
     * is founded (a settlement refused as a town stands empty and unrecorded).
     */
    private static void village(ServerPlayer player, Geography g, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        if (!start.isValid()) {
            return;
        }
        String key = LandmarkDiscovery.villageKey(level.dimension(), start.getChunkPos());
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        if (LandmarkDiscovery.found(all, key)) {
            return;
        }
        BlockPos at = start.getChunkPos().getMiddleBlockPosition(pos.getY());
        String name;
        if (g != null) {
            // The same names a town founded here takes (Places.settlementNames), worked out once off the server thread.
            List<String> names = g.settlementNamesNow(at.getX(), at.getZ());
            name = names.isEmpty() ? null : names.get(0);
        } else {
            Optional<Towns.Town> town = Towns.at(level, at).or(() -> Towns.at(level, pos));
            name = town.map(Towns.Town::name).orElse(null);
            at = town.map(Towns.Town::hall).orElse(at);
        }
        if (name == null) {
            return; // still working it out (or not founded yet); the next check announces it
        }
        // A town below the ground is marked at its way in, with how far down it lies (#2753, Core's WayIn); one with no
        // way in (an Undergarden town, under the layer's own roof) where it stands, with no depth.
        Optional<WayIn.Entry> way = WayIn.of(start);
        BlockPos mark = way.map(WayIn.Entry::gate).orElse(at);
        LandmarkDiscovery.record(player, all, key, name, "village", mark, way.map(WayIn.Entry::below).orElse(0));
        LandmarkDiscovery.announce(player, name, Discoveries.credit(player, key, "village", mark, Component.literal("Village")));
        ExileWilderness.LOGGER.info("Places: {} found the village {} at {}", player.getGameProfile().getName(), name, mark.toShortString());
    }

    /** What a region is and the character levels it is meant for: "Fells, levels 60 to 180". */
    private static String withLevels(Geography g, Region r) {
        var band = Places.levels(g.regions().cells().ringName(r.key().ring()));
        return r.kind().label + (band == null ? "" : ", " + band.text());
    }
}
