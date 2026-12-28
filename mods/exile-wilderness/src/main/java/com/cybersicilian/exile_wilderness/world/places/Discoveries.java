package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.DiscoveryXp;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.world.border.DimensionBorders;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/**
 * Who found each place first, for the whole server, and the Exploration XP a find is worth. Every place a player
 * finds for themselves (a region, river, lake, peak, village or landmark) comes here once: the first on the server is
 * written down by name, and the place's title says "Discovered by" them for everyone after. XP goes through Exile
 * Core, which hands over its award over IMC ("exploration_xp": a BiConsumer of ServerPlayer and base XP), so neither
 * mod needs the other; without Core no XP is given and the names are still kept. The region and the land that hold the
 * world spawn are written down like the rest but train nothing: every character wakes in them.
 */
public final class Discoveries extends SavedData {
    private static final String FILE = "exile_wilderness_discoveries";
    private static volatile BiConsumer<ServerPlayer, Double> award;
    private static volatile double unit;

    /** key -> {by, uuid, day}: who found it first. */
    private final CompoundTag firsts;

    // Only the union is saved. Views belong to this world and expire with the player object.
    private record LastView(ResourceLocation dimension, ChunkTrackingView.Positioned area) {}
    private final Map<ServerPlayer, LastView> lastViews = new WeakHashMap<>();
    private final Map<ResourceLocation, LongSet> visited = new HashMap<>();
    private final CompoundTag ceilings = new CompoundTag();
    private static final ResourceLocation SURFACE = net.minecraft.world.level.Level.OVERWORLD.location();

    static Discoveries load(CompoundTag tag, HolderLookup.Provider registries) {
        Discoveries data = new Discoveries(tag.getCompound("firsts"));
        data.restore(SURFACE, tag.getLongArray("visited"));
        CompoundTag layers = tag.getCompound("visitedLayers");
        for (String key : layers.getAllKeys()) {
            ResourceLocation dimension = ResourceLocation.tryParse(key);
            if (dimension == null || SURFACE.equals(dimension)) continue;
            CompoundTag layer = layers.getCompound(key);
            data.restore(dimension, layer.getLongArray("chunks"));
            data.ceilings.putBoolean(key, layer.getBoolean("ceiling"));
        }
        return data;
    }

    private void restore(ResourceLocation dimension, long[] cells) {
        visited.put(dimension, new LongOpenHashSet(cells));
    }

    static void visit(ServerPlayer player) {
        if (player.isSpectator() || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        var level = player.serverLevel();
        ResourceLocation dimension = level.dimension().location();
        if (!SURFACE.equals(dimension) && DimensionBorders.onGlobe(dimension).isEmpty()) return;
        // ChunkMap already clamps each client's request to the server limit. The
        // tracking border includes an extra loading ring, outside the actual view.
        ChunkTrackingView view = player.getChunkTrackingView();
        if (!(view instanceof ChunkTrackingView.Positioned area) || !area.center().equals(player.chunkPosition())) return;
        Discoveries data = of(player.server);
        LastView last = data.lastViews.get(player);
        if (last != null && last.dimension().equals(dimension) && last.area().equals(area)) return;
        data.lastViews.put(player, new LastView(dimension, area));
        data.recordView(dimension, level.dimensionType().hasCeiling(), area);
    }

    void recordView(ResourceLocation dimension, boolean ceiling, ChunkTrackingView.Positioned area) {
        if (!SURFACE.equals(dimension)) {
            String key = dimension.toString();
            if (ceilings.getBoolean(key) != ceiling) setDirty();
            ceilings.putBoolean(key, ceiling);
        }
        if (reveal(area, visited.computeIfAbsent(dimension, k -> new LongOpenHashSet()))) setDirty();
    }

    /** Merge only the inner tracking view. No generation, level lookups or interpolation between centres. */
    static boolean reveal(ChunkTrackingView.Positioned area, LongSet visible) {
        int cx = area.center().x;
        int cz = area.center().z;
        int radius = area.viewDistance();
        int before = visible.size();
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (area.isInViewDistance(x, z)) visible.add(ChunkPos.asLong(x, z));
            }
        }
        return visible.size() != before;
    }

    private Discoveries(CompoundTag firsts) {
        this.firsts = firsts;
    }

    private static final Factory<Discoveries> FACTORY = new Factory<>(() -> new Discoveries(new CompoundTag()),
            Discoveries::load, null);

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("firsts", firsts.copy());
        // Keep the .7 union readable by older exporters. Other dimensions never share its coordinates.
        tag.putLongArray("visited", visited.containsKey(SURFACE) ? visited.get(SURFACE).toLongArray() : new long[0]);
        CompoundTag layers = new CompoundTag();
        visited.forEach((dimension, cells) -> {
            if (SURFACE.equals(dimension)) return;
            CompoundTag layer = new CompoundTag();
            layer.putLongArray("chunks", cells.toLongArray());
            layer.putBoolean("ceiling", ceilings.getBoolean(dimension.toString()));
            layers.put(dimension.toString(), layer);
        });
        tag.put("visitedLayers", layers);
        return tag;
    }

    private static Discoveries of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    /** Server thread. The union only grows. Copy it for the atlas worker only when new cells exist. */
    public static long[] surfaceVisitsSince(MinecraftServer server, int count) {
        LongSet cells = of(server).visited.get(SURFACE);
        return cells == null || cells.size() == count ? null : cells.toLongArray();
    }

    @SuppressWarnings("unchecked")
    public static void onImc(InterModProcessEvent event) {
        event.getIMCStream("exploration_xp"::equals).forEach(m -> {
            if (m.messageSupplier().get() instanceof BiConsumer<?, ?> f) {
                award = (BiConsumer<ServerPlayer, Double>) f;
                ExileWilderness.LOGGER.info("Places: finding places trains {}'s Exploration", m.senderModId());
            }
        });
    }

    /** Forget the worked-out XP unit (a new world, or new data). */
    static void reset() {
        unit = 0;
    }

    /** Who found this place first on the server, or null if nobody has. */
    public static String firstBy(MinecraftServer server, String key) {
        CompoundTag e = of(server).firsts.getCompound(key);
        return e.contains("by") ? e.getString("by") : null;
    }

    /** How many places this player was first on the server to find. */
    public static int firstsBy(MinecraftServer server, java.util.UUID player) {
        CompoundTag all = of(server).firsts;
        int n = 0;
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            if (e.hasUUID("uuid") && e.getUUID("uuid").equals(player)) n++;
        }
        return n;
    }

    /** Their line in the credits (#1257): the places they found first, when there are any. */
    public static java.util.List<Component> credit(ServerPlayer player) {
        int n = firstsBy(player.server, player.getUUID());
        return n == 0 ? java.util.List.of() : java.util.List.of(Component.translatable("exile_wilderness.credits.firsts", n));
    }

    /**
     * A player has found a place for the first time themselves. Writes them down if they're first on the server,
     * awards the Exploration XP, and returns the title's line: what the place is, and who discovered it.
     */
    public static Component credit(ServerPlayer player, String key, String kind, BlockPos at, Component label) {
        MinecraftServer server = player.server;
        Discoveries d = of(server);
        boolean first = !d.firsts.contains(key);
        if (first) {
            CompoundTag e = new CompoundTag();
            e.putString("by", Characters.name(player));
            e.putUUID("uuid", player.getUUID());
            e.putLong("day", server.overworld().getDayTime() / 24000L);
            d.firsts.put(key, e);
            d.setDirty();
        }
        double xp = xp(player, key, kind, at, first);
        if (xp > 0 && award != null) {
            award.accept(player, xp);
        }
        ExileWilderness.LOGGER.info("Places: {} found {} ({}){}, {} Exploration XP", player.getGameProfile().getName(), key,
                kind, first ? " first on the server" : "", Math.round(xp));
        String by = d.firsts.getCompound(key).getString("by");
        Component line = label.copy();
        String in = PlaceDiscovery.area(kind) ? null : LandmarkDiscovery.regionOf(player, at);
        if (in != null) { // places nest: a landmark, village, peak or river lies in a region
            line = Component.translatable("exile_wilderness.place_in", label, in);
        }
        return line.copy().append(Component.literal(" · ")).append(Component.translatable("exile_wilderness.discovered_by", by));
    }

    private static double xp(ServerPlayer player, String key, String kind, BlockPos at, boolean first) {
        DiscoveryXp rule = Places.discoveryXp();
        Geography g = Places.of(player.server.overworld());
        BlockPos wake = player.server.overworld().getSharedSpawnPos();
        if (rule == null || g == null || g.holds(key, wake.getX(), wake.getZ())) {
            return 0;
        }
        if (unit <= 0) {
            int border = RingInstaller.borderRadius() > 0 ? RingInstaller.borderRadius() : 10000;
            unit = rule.unit(g.regions().cells(), border);
        }
        int ring = player.level() == player.server.overworld()
                ? DiscoveryXp.ring(g.regions().cells(), at.getX(), at.getZ()) : rule.offMapRing();
        return rule.xp(unit, kind, ring, first);
    }
}
