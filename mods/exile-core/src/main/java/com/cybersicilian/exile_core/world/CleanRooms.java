package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.CleanRoom.Spec;
import com.cybersicilian.exile.rules.CleanRoom.Test;
import com.cybersicilian.exile.rules.CleanRoom.Verdict;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The clean room (#450) in a real level: precision parts ({@link #PRODUCTS}) are made only in a room
 * {@link CleanRoom} judges clean. A machine asks {@link #allows} before it starts; when the room fails, the players
 * near the machine see the knock and a ghost of what the room lacks ({@code shows} in the data, one item per test).
 * The rule's numbers and materials are data: {@code data/<ns>/exile/clean_room/*.json} (the last file read wins).
 * Verdicts are cached per machine for {@link #TTL} ticks, so a machine that asks every tick scans its room rarely.
 */
public final class CleanRooms extends SimpleJsonResourceReloadListener {
    public static final CleanRooms INSTANCE = new CleanRooms();
    /** What only a clean room makes: AE2's processors, CelesTech's implants. */
    public static final TagKey<Item> PRODUCTS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "clean_room_products"));
    static final long TTL = 100;
    private static final double CUE_RANGE = 8.0;
    private static final Verdict NO_ROOM = new Verdict(Optional.of(Test.SEALED), 0, 1, 0.0);

    private record Cached(long at, Verdict verdict) {}

    private volatile Spec spec = new Spec(2, 64, 0.8, "cleanroom", Set.of(), List.of());
    private volatile Map<Test, Item> shows = Map.of();
    private final Map<String, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Cached> e) { return size() > 256; }
    };

    private CleanRooms() { super(new Gson(), "exile/clean_room"); }

    public Spec spec() { return spec; }

    /** Does making {@code product} need a clean room? */
    public static boolean needs(ItemStack product) { return !product.isEmpty() && product.is(PRODUCTS); }

    /**
     * May a machine at {@code pos} make {@code product} now? Always on the client (the server decides) and for
     * anything not in {@link #PRODUCTS}. When the room fails and its verdict is fresh, nearby players are cued.
     */
    public static boolean allows(Level level, BlockPos pos, ItemStack product) {
        if (!(level instanceof ServerLevel server) || !needs(product)) return true;
        Cached c = INSTANCE.cached(server, pos);
        if (c.verdict.clean()) return true;
        if (c.at == server.getGameTime()) INSTANCE.cueFailure(server, pos, c.verdict.failed().orElseThrow());
        return false;
    }

    /** The clean room verdict for the room around {@code pos}, fresh (for commands and tests). */
    public static Verdict judge(Level level, BlockPos pos) {
        RoomSummary room = RoomSummaries.around(level, pos);
        return room == null ? NO_ROOM : CleanRoom.judge(room, INSTANCE.spec);
    }

    private synchronized Cached cached(ServerLevel level, BlockPos pos) {
        String key = level.dimension().location() + "@" + pos.asLong();
        long now = level.getGameTime();
        Cached c = cache.get(key);
        if (c == null || now - c.at >= TTL || now < c.at) {
            c = new Cached(now, judge(level, pos));
            cache.put(key, c);
        }
        return c;
    }

    private void cueFailure(ServerLevel level, BlockPos pos, Test failed) {
        ItemStack ghost = new ItemStack(shows.getOrDefault(failed, Items.BARRIER));
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(pos.getCenter()) <= CUE_RANGE * CUE_RANGE) Cue.want(p, pos, ghost);
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        synchronized (this) { cache.clear(); }
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                spec = new Spec(GsonHelper.getAsInt(o, "max_doors"), GsonHelper.getAsInt(o, "volume_per_filter"),
                        GsonHelper.getAsDouble(o, "clean_share"), GsonHelper.getAsString(o, "filter_hint"),
                        new HashSet<>(strings(GsonHelper.getAsJsonArray(o, "filter_materials"))),
                        strings(GsonHelper.getAsJsonArray(o, "clean_materials")));
                Map<Test, Item> s = new EnumMap<>(Test.class);
                JsonObject sh = GsonHelper.getAsJsonObject(o, "shows", new JsonObject());
                for (Test t : Test.values()) {
                    if (sh.has(t.id())) s.put(t, BuiltInRegistries.ITEM.get(ResourceLocation.parse(sh.get(t.id()).getAsString())));
                }
                shows = s;
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad clean room file {}: {}", file, ex.getMessage());
            }
        });
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(e -> out.add(e.getAsString()));
        return out;
    }
}
