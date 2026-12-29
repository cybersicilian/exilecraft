package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.survey.SurveyRules.Layer;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Landmass;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Names on maps: an overworld map in your hand is lettered with the geography it covers (regions, seas, islands and
 * lands, peaks, rivers and lakes, and privileged places such as the Grove of Einhar) and the villages and landmarks
 * you have found on it. A name goes on only once the map has been drawn where it stands, so a map is lettered as it
 * fills in. The labels are map decorations (drawn by
 * {@code client.MapLabels}); vanilla doesn't save those, so they are put back whenever the map is held again. A map of
 * another dimension (the Undergarden's) has no geography to letter, only the finds made in that dimension, in its own
 * x and z (#2760): an Undergarden town at its hall.
 */
public final class PlaceMaps {
    public static final DeferredRegister<MapDecorationType> TYPES = DeferredRegister.create(Registries.MAP_DECORATION_TYPE, ExileWilderness.MODID);

    /** What a label names; each has its own decoration type, so the client letters it in its own style. */
    public enum Label {
        REGION("label"), SEA("label"), WATER("label"), PEAK("peak"), VILLAGE("village"), LANDMARK("landmark"),
        /** A town below the ground (#2753), marked at its way in: a cave mouth over a stair, its depth after its name. */
        CAVERN("cavern"),
        /** An island or land: lettered across it when it is big enough to read at the map's scale. */
        LAND("label"),
        /** A named landform you have found (a tor, a crater lake): small, the name alone. */
        SITE("label");

        /** The decoration's icon in textures/map/decorations ("label" is blank: the name alone). */
        public final String icon;

        Label(String icon) {
            this.icon = icon;
        }
    }

    public static final Map<Label, DeferredHolder<MapDecorationType, MapDecorationType>> TYPE = new EnumMap<>(Label.class);

    static {
        for (Label l : Label.values()) {
            TYPE.put(l, TYPES.register(l.name().toLowerCase(java.util.Locale.ROOT), () -> new MapDecorationType(
                    ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, l.icon), true, -1, false, false)));
        }
    }

    /** One name to letter: its decoration id, what it is, the name, and where. */
    record Placed(String id, Label label, String name, int x, int z) {
    }

    private static final int MAX_EACH = 12;
    /** The most maps whose geography is kept; past it the least lately lettered goes (not all at once). */
    private static final int GEOGRAPHY_KEPT = 2048;
    /**
     * Each map's geography, worked out once off-thread: by map id, centre and scale. Least lately used goes first: it
     * used to be cleared outright past 512, and a full atlas (512 maps) and a loose map or two then re-queued every
     * map's geography on each pass, a burst of work on the shared pool every few seconds.
     */
    private static final Map<String, CompletableFuture<List<Placed>>> GEOGRAPHY = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CompletableFuture<List<Placed>>> eldest) {
                    return size() > GEOGRAPHY_KEPT;
                }
            });

    private PlaceMaps() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        drawCarried(player);
        if (player.tickCount % 40 != 25) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            MapId id = stack.is(Items.FILLED_MAP) ? stack.get(DataComponents.MAP_ID) : null;
            MapItemSavedData data = id == null ? null : MapItem.getSavedData(id, player.level());
            if (data != null) {
                letter(player, id, data);
            }
        }
    }

    /**
     * Maps in the hotbar keep drawing as you walk, as one in hand does (vanilla draws only the held one). Each draws a
     * sixteenth of its columns per update, as vanilla's does. One carried map is drawn a tick, in turn, and only one whose
     * area you stand in or near (FPS pass, 4 Dec: a hotbar of maps drew every one of them every tick, each pixel through
     * the map inking), so a hotbar of maps costs what holding one would.
     */
    private static void drawCarried(ServerPlayer player) {
        Inventory inv = player.getInventory();
        int size = Inventory.getSelectionSize();
        for (int k = 0; k < size; k++) {
            int slot = (player.tickCount + k) % size;
            ItemStack stack = inv.getItem(slot);
            if (slot == inv.selected || !(stack.getItem() instanceof MapItem map)) {
                continue;
            }
            MapItemSavedData data = MapItem.getSavedData(stack, player.level());
            if (data != null && !data.locked && data.dimension.equals(player.level().dimension()) && within(data, player)) {
                map.update(player.level(), player, data);
                return;
            }
        }
    }

    /** Whether the player stands within a map's area or the reach it draws round them (vanilla's 128 / scale). */
    private static boolean within(MapItemSavedData data, ServerPlayer player) {
        int scale = 1 << data.scale;
        double reach = 64.0 * scale + 128.0;
        return Math.abs(player.getX() - data.centerX) <= reach && Math.abs(player.getZ() - data.centerZ) <= reach;
    }

    /**
     * Letters one map (the atlas's maps come here too): an overworld map's geography once worked out, and the holder's
     * finds in the map's own dimension (#2760).
     */
    public static void letter(ServerPlayer player, MapId id, MapItemSavedData data) {
        letter(player, id, data, finds(player));
    }

    /** As {@link #letter(ServerPlayer, MapId, MapItemSavedData)}, with the holder's finds read once for many maps. */
    public static void letter(ServerPlayer player, MapId id, MapItemSavedData data, Finds finds) {
        Geography g = data.dimension.equals(Level.OVERWORLD) ? Places.of(player.server.overworld()) : null;
        int size = 128 << data.scale;
        int cx = data.centerX;
        int cz = data.centerZ;
        List<Placed> geo = g == null ? List.of() : GEOGRAPHY.computeIfAbsent(id.id() + "@" + cx + "," + cz + "," + data.scale,
                k -> CompletableFuture.supplyAsync(() -> geography(g, cx, cz, size), Places.work())
                        .exceptionally(t -> {
                            ExileWilderness.LOGGER.warn("Places: couldn't letter map {}", id.id(), t);
                            return List.of();
                        })).getNow(null);
        if (geo == null) {
            return; // still working it out; the next check letters it
        }
        List<Placed> all = new ArrayList<>(geo);
        all.addAll(finds.on(data.dimension, cx, cz, size));
        ServerLevel level = player.serverLevel();
        List<Placed> visible = new ArrayList<>();
        for (Placed p : all) {
            if (explored(data, p.x(), p.z())) {
                data.addDecoration(TYPE.get(p.label()), level, p.id(), p.x(), p.z(), 0, Component.literal(p.name()));
                visible.add(p);
            }
        }
        PhotoNetwork.lettered(player, id.id(), data.dimension.location().toString(), visible);
    }

    /** The regions, seas, islands and lands, peaks, rivers and lakes a map covers. A river is lettered where it runs nearest the middle. */
    static List<Placed> geography(Geography g, int cx, int cz, int size) {
        int half = size / 2;
        int radius = (int) (half * 1.42);
        List<Placed> out = new ArrayList<>();
        int regions = 0;
        for (Region r : g.regionsWithin(cx, cz, radius)) {
            if (inside(cx, cz, half, r.x(), r.z()) && regions++ < MAX_EACH) {
                out.add(new Placed(ExileWilderness.MODID + ":region/" + r.key().id(),
                        r.kind().water() ? Label.SEA : Label.REGION, r.title(), r.x(), r.z()));
            }
            Region.Peak p = r.peak();
            if (p != null && inside(cx, cz, half, p.x(), p.z())) {
                out.add(new Placed(ExileWilderness.MODID + ":peak/" + r.key().id(), Label.PEAK, p.name(), p.x(), p.z()));
            }
        }
        // The privileged places (docs/grove-of-einhar.md) are lettered like regions, over the generated region they sit in.
        for (Privileged p : PrivilegedPlaces.places()) {
            if (inside(cx, cz, half, p.x(), p.z())) {
                out.add(new Placed(ExileWilderness.MODID + ":privileged/" + p.id(), Label.REGION, p.name(), p.x(), p.z()));
            }
        }
        if (regions == 0) { // a map smaller than a region: name the one it's in, in its middle
            Privileged held = PrivilegedPlaces.at(cx, cz).orElse(null);
            if (held == null) {
                Region r = g.regionAt(cx, cz);
                out.add(new Placed(ExileWilderness.MODID + ":region/" + r.key().id(),
                        r.kind().water() ? Label.SEA : Label.REGION, r.title(), cx, cz));
            } else if (!inside(cx, cz, half, held.x(), held.z())) {
                out.add(new Placed(ExileWilderness.MODID + ":privileged/" + held.id(), Label.REGION, held.name(), cx, cz));
            }
        }
        // Land big enough to read: a hundredth of the map's area or more, its middle on the map.
        double mapKm2 = (double) size * size / 1e6;
        int lands = 0;
        for (Landmass l : g.landWithin(cx, cz, radius)) {
            if (l.km2() >= mapKm2 / 100 && inside(cx, cz, half, l.x(), l.z()) && lands++ < MAX_EACH) {
                out.add(new Placed(ExileWilderness.MODID + ":land/" + l.key(), Label.LAND, l.title(), l.x(), l.z()));
            }
        }
        int waters = 0;
        for (WaterBody w : g.waterWithin(cx, cz, radius)) {
            long best = Long.MAX_VALUE;
            int bx = 0;
            int bz = 0;
            for (long key : w.samples()) {
                int x = Seeded.unpackX(key) * w.step();
                int z = Seeded.unpackZ(key) * w.step();
                long d = (long) (x - cx) * (x - cx) + (long) (z - cz) * (z - cz);
                if (d < best && inside(cx, cz, half - 8, x, z)) {
                    best = d;
                    bx = x;
                    bz = z;
                }
            }
            if (best != Long.MAX_VALUE && waters++ < MAX_EACH) {
                out.add(new Placed(ExileWilderness.MODID + ":water/" + w.id(), Label.WATER, w.title(), bx, bz));
            }
        }
        return out;
    }

    /** The villages, landmarks and named landforms this player has found on the map, in the map's dimension. */
    /**
     * The holder's finds, read once for a pass over many maps: the atlas letters dozens at a time, and each used to
     * read the survey layers (an inventory search) and walk every find the player has made.
     */
    public static final class Finds {
        private final ServerPlayer player;
        private final boolean shown;
        private final Map<ResourceKey<Level>, List<Placed>> byDimension = new HashMap<>();

        private Finds(ServerPlayer player) {
            this.player = player;
            this.shown = Survey.layers(player).contains(Layer.STRUCTURES); // the sites wait for the sextant
        }

        List<Placed> on(ResourceKey<Level> dimension, int cx, int cz, int size) {
            if (!shown) {
                return List.of();
            }
            List<Placed> out = new ArrayList<>();
            for (Placed p : byDimension.computeIfAbsent(dimension, d -> found(player, d))) {
                if (inside(cx, cz, size / 2, p.x(), p.z())) {
                    out.add(p);
                }
            }
            return out;
        }
    }

    public static Finds finds(ServerPlayer player) {
        return new Finds(player);
    }

    static List<Placed> found(ServerPlayer player, ResourceKey<Level> dimension, int cx, int cz, int size) {
        List<Placed> out = new ArrayList<>();
        for (Placed p : found(player, dimension)) {
            if (inside(cx, cz, size / 2, p.x(), p.z())) {
                out.add(p);
            }
        }
        return out;
    }

    /** Every find the holder has made in this dimension, wherever it lies. */
    private static List<Placed> found(ServerPlayer player, ResourceKey<Level> dimension) {
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        List<Placed> out = new ArrayList<>();
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            // Story objectives are private, temporary directions, never discovered landmarks.
            if (e.getBoolean("objective") || !LandmarkDiscovery.in(e, dimension)) {
                continue;
            }
            Label l = !"village".equals(e.getString("kind")) ? Label.LANDMARK : e.getInt("below") > 0 ? Label.CAVERN : Label.VILLAGE;
            add(out, key, l, e);
        }
        // Regions, rivers, lakes and peaks are lettered from the geography itself; landforms only once found.
        CompoundTag land = player.getPersistentData().getCompound(PlaceDiscovery.KEY);
        for (String key : land.getAllKeys()) {
            CompoundTag e = land.getCompound(key);
            if (e.getString("kind").startsWith("site/") && LandmarkDiscovery.in(e, dimension)) {
                add(out, key, Label.SITE, e);
            }
        }
        return out;
    }

    private static void add(List<Placed> out, String key, Label label, CompoundTag e) {
        out.add(new Placed(ExileWilderness.MODID + ":found/" + key, label, e.getString("name") + depth(e.getInt("below")),
                e.getInt("x"), e.getInt("z")));
    }

    /** A place below the ground carries its depth after its name, a figure under a down arrow ("Hollowmere ↓54"); "" on the ground. */
    static String depth(int below) {
        return below > 0 ? " \u2193" + below : "";
    }

    static boolean inside(int cx, int cz, int half, int x, int z) {
        return Math.abs(x - cx) < half && Math.abs(z - cz) < half;
    }

    /** Whether the map has been drawn at (x, z). */
    private static boolean explored(MapItemSavedData data, int x, int z) {
        int s = 1 << data.scale;
        int px = Math.floorDiv(x - data.centerX, s) + 64;
        int pz = Math.floorDiv(z - data.centerZ, s) + 64;
        return px >= 0 && px < 128 && pz >= 0 && pz < 128 && data.colors[px + pz * 128] != 0;
    }
}
