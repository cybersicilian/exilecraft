package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_wilderness.world.places.PlaceMaps;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What a carried atlas does each tick: draws the map you stand on (as a map in hand would), starts a new map by itself
 * when you walk off every map it has (on vanilla's map grid, so the new one meets the last edge to edge; no paper),
 * letters its maps with place names, and sends the maps round you to your client for the minimap. Vanilla sends a
 * map's pixels only to players carrying that map loose, so the atlas sends its own: what changed since it last sent.
 * It also takes in the filled maps you carry loose ({@link #gather}), so adding one needs no click.
 *
 * Lag (10 Dec): a held atlas used to letter and compare every one of its maps each half second, reading the holder's
 * finds afresh for each, and loaded every map from disk in the tick it was first held. Now a pass visits at most
 * {@link #VISITS} maps (unsent ones first, nearest first, then the rest in turn), and the finds are read once a pass.
 * Drawing a map makes vanilla keep the drawer as one of its holders, which it drops only for loose maps; the atlas lets
 * go of its maps' holders when the player leaves or dies ({@link #release}), so old player objects aren't kept.
 */
public final class AtlasTicker {
    /** What each player's client was last sent, per map: pixels and decorations. Not saved; a login sends afresh. */
    private record Sent(byte[] colours, List<MapDecoration> decorations) {
    }

    /** Per player: what was sent, where the turn through a held atlas stands, and the maps it drew as their holder. */
    private static final class Reader {
        final Map<Integer, Sent> sent = new HashMap<>();
        final Set<Integer> drawn = new HashSet<>();
        int turn;
    }

    private static final Map<UUID, Reader> READERS = new ConcurrentHashMap<>();

    private static Reader reader(ServerPlayer player) {
        return READERS.computeIfAbsent(player.getUUID(), u -> new Reader());
    }

    private AtlasTicker() {
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Reader r = READERS.remove(event.getEntity().getUUID());
        if (r != null && event.getEntity() instanceof ServerPlayer player) {
            release(player, r.drawn);
        }
    }

    /**
     * A respawn (a death, or the way home from the End) makes a new player object: let the old one's maps go. What was
     * sent stays true, since the client keeps its map data across a respawn.
     */
    public static void onClone(PlayerEvent.Clone event) {
        Reader r = READERS.get(event.getOriginal().getUUID());
        if (r != null && event.getOriginal() instanceof ServerPlayer old) {
            release(old, r.drawn);
            r.drawn.clear();
        }
    }

    /** Takes the player off the holders vanilla keeps for each map the atlas drew; only maps already in memory. */
    private static void release(ServerPlayer player, Set<Integer> drawn) {
        for (int id : drawn) {
            MapItemSavedData data = player.server.overworld().getMapData(new MapId(id));
            if (data != null) {
                data.carriedBy.removeIf(h -> h.player == player);
                data.carriedByPlayers.remove(player);
            }
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ItemStack atlas = AtlasFinder.find(player);
        if (atlas.isEmpty()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        String dim = level.dimension().location().toString();
        AtlasContents c = AtlasItem.contents(atlas);
        AtlasContents.Sheet here = c.at(dim, player.getX(), player.getZ());
        if (here == null && !c.full() && player.tickCount % 10 == 0) {
            here = startMap(player, atlas, c);
        }
        if (here != null) {
            MapItemSavedData data = level.getMapData(new MapId(here.id()));
            if (data != null && !data.locked) {
                ((MapItem) Items.FILLED_MAP).update(level, player, data);
                reader(player).drawn.add(here.id());
            }
        }
        if (player.tickCount % 10 == 3) {
            sendHeld(player, level, dim);
        }
        if (player.tickCount % 20 == 13) {
            gather(player, atlas);
        }
        if (player.tickCount % 20 == 7) {
            List<AtlasContents.Sheet> near = near(AtlasItem.contents(atlas), dim, player);
            PlaceMaps.Finds finds = near.isEmpty() || player.tickCount % 40 != 7 ? null : PlaceMaps.finds(player);
            Reader r = reader(player);
            for (AtlasContents.Sheet s : near) {
                MapItemSavedData data = level.getMapData(new MapId(s.id()));
                if (data != null) {
                    if (finds != null) {
                        PlaceMaps.letter(player, new MapId(s.id()), data, finds);
                    }
                    send(player, r, s.id(), data);
                }
            }
        }
    }

    /**
     * Binds into the atlas every filled map in the inventory it doesn't hold yet, one copy each (#2248). Maps in either
     * hand stay loose, so you can still hold one up or hang it, and so do locked maps: locking one at the cartography
     * table is how a map is kept for a wall.
     */
    private static void gather(ServerPlayer player, ItemStack atlas) {
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        List<ItemStack> loose = new ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack stack = inv.items.get(i);
            MapId id = stack.get(DataComponents.MAP_ID);
            MapItemSavedData data = id == null ? null : player.serverLevel().getMapData(id);
            if (i != inv.selected && stack.getItem() instanceof MapItem && data != null && !data.locked) {
                loose.add(stack);
            }
        }
        if (AtlasItem.bind(atlas, loose, player.level())) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
        }
    }

    /** Maps a held (open) atlas sends each pass, nearest first, so a big atlas fills in over a few seconds. */
    private static final int READING_BUDGET = 8;
    /** Maps a pass looks at (letters and compares) at most: a 512-map atlas comes round in about 16 seconds. */
    private static final int VISITS = 16;

    /**
     * While an atlas is in hand (open or about to be), every map it holds in this dimension goes to the client, not
     * only those round you, lettered first: the atlas screen shows them all. Maps not yet sent go first, nearest
     * first; then a pass takes the next few in turn, for what changed.
     */
    private static void sendHeld(ServerPlayer player, ServerLevel level, String dim) {
        ItemStack held = player.getMainHandItem().getItem() instanceof AtlasItem ? player.getMainHandItem() : player.getOffhandItem();
        if (!(held.getItem() instanceof AtlasItem)) {
            return;
        }
        List<AtlasContents.Sheet> sheets = new ArrayList<>();
        for (AtlasContents.Sheet s : AtlasItem.contents(held).maps()) {
            if (s.dimension().equals(dim)) {
                sheets.add(s);
            }
        }
        if (sheets.isEmpty()) {
            return;
        }
        Reader r = reader(player);
        PlaceMaps.Finds finds = PlaceMaps.finds(player);
        List<AtlasContents.Sheet> unsent = new ArrayList<>();
        for (AtlasContents.Sheet s : sheets) {
            if (!r.sent.containsKey(s.id())) {
                unsent.add(s);
            }
        }
        unsent.sort(Comparator.comparingDouble(s -> Math.abs(s.x() - player.getX()) + Math.abs(s.z() - player.getZ())));
        int budget = READING_BUDGET;
        int visits = VISITS;
        for (AtlasContents.Sheet s : unsent) {
            if (budget == 0 || visits-- == 0) {
                return;
            }
            if (visit(player, level, r, s, finds)) {
                budget--;
            }
        }
        for (int i = 0; i < sheets.size() && budget > 0 && visits-- > 0; i++) {
            AtlasContents.Sheet s = sheets.get(Math.floorMod(r.turn++, sheets.size()));
            if (visit(player, level, r, s, finds)) {
                budget--;
            }
        }
    }

    /** Letters one map and sends what changed; whether anything was sent. */
    private static boolean visit(ServerPlayer player, ServerLevel level, Reader r, AtlasContents.Sheet s, PlaceMaps.Finds finds) {
        MapItemSavedData data = level.getMapData(new MapId(s.id()));
        if (data == null) {
            return false;
        }
        PlaceMaps.letter(player, new MapId(s.id()), data, finds);
        return send(player, r, s.id(), data);
    }

    /** A new map, centred on vanilla's grid cell for this spot at the atlas's scale. */
    private static AtlasContents.Sheet startMap(ServerPlayer player, ItemStack atlas, AtlasContents c) {
        ItemStack made = MapItem.create(player.level(), player.getBlockX(), player.getBlockZ(), (byte) c.scale(), true, false);
        MapId id = made.get(DataComponents.MAP_ID);
        MapItemSavedData data = id == null ? null : player.serverLevel().getMapData(id);
        if (data == null) {
            return null;
        }
        AtlasContents.Sheet sheet = new AtlasContents.Sheet(id.id(), data.centerX, data.centerZ, data.scale,
                data.dimension.location().toString());
        atlas.set(Atlases.CONTENTS.get(), c.with(sheet));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.6f, 1.0f);
        return sheet;
    }

    /** The atlas's maps in this dimension within a map's width of the player: what the minimap can show. */
    static List<AtlasContents.Sheet> near(AtlasContents c, String dim, ServerPlayer player) {
        List<AtlasContents.Sheet> out = new ArrayList<>();
        for (AtlasContents.Sheet s : c.maps()) {
            int reach = s.half() * 2;
            if (s.dimension().equals(dim) && Math.abs(player.getX() - s.x()) < reach && Math.abs(player.getZ() - s.z()) < reach) {
                out.add(s);
            }
        }
        return out;
    }

    /** Sends the part of the map that changed since this player was last sent it (all of it, the first time). */
    private static boolean send(ServerPlayer player, Reader r, int id, MapItemSavedData data) {
        Map<Integer, Sent> sent = r.sent;
        Sent was = sent.get(id);
        List<MapDecoration> decorations = new ArrayList<>();
        data.getDecorations().forEach(decorations::add);
        MapItemSavedData.MapPatch patch = was == null ? patch(data.colors, 0, 0, 127, 127) : diff(was.colours(), data.colors);
        boolean newDecorations = was == null || !was.decorations().equals(decorations);
        if (patch == null && !newDecorations) {
            return false;
        }
        player.connection.send(new ClientboundMapItemDataPacket(new MapId(id), data.scale, data.locked,
                newDecorations ? decorations : null, patch));
        sent.put(id, new Sent(data.colors.clone(), decorations));
        return true;
    }

    /** The smallest rectangle holding every changed pixel, or null if none changed. */
    private static MapItemSavedData.MapPatch diff(byte[] was, byte[] now) {
        int x0 = 128;
        int z0 = 128;
        int x1 = -1;
        int z1 = -1;
        for (int i = 0; i < now.length; i++) {
            if (was[i] != now[i]) {
                int x = i & 127;
                int z = i >> 7;
                x0 = Math.min(x0, x);
                z0 = Math.min(z0, z);
                x1 = Math.max(x1, x);
                z1 = Math.max(z1, z);
            }
        }
        return x1 < 0 ? null : patch(now, x0, z0, x1, z1);
    }

    private static MapItemSavedData.MapPatch patch(byte[] colours, int x0, int z0, int x1, int z1) {
        int w = x1 - x0 + 1;
        int h = z1 - z0 + 1;
        byte[] out = new byte[w * h];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                out[x + z * w] = colours[x0 + x + (z0 + z) * 128];
            }
        }
        return new MapItemSavedData.MapPatch(x0, z0, w, h, out);
    }
}
