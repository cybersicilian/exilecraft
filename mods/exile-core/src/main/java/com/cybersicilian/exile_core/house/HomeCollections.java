package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.storage.ShownThings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a home holds, read when its owner's home is rescanned (a change settles, or the owner logs in; never per tick):
 * Hoarding pays when one item's stock in the home's stockpiles reaches a doubling the owner has never had (64, 128,
 * 256, ...), and Curating pays for each kind of thing put on show there for the first time: in an item frame, or held by
 * a display block ({@link #DISPLAYS}: a pedestal, shelf, jar, display case or fish tank), creatures kept in one included. The
 * records live in the owner's persistent data ({@link NicheActs#memo}).
 */
public final class HomeCollections {
    static final long HOARD_FROM = 64;
    static final int MAX_CURATED = 512, MAX_NEW_PER_SCAN = 5;
    static final String BEST = "hoard_best", CURATED = "curated", CREATURE = "creature/";
    /** Blocks that put what they hold on show (#1008): trophy stands, shelves, jars, display cases, fish tanks. */
    public static final TagKey<Block> DISPLAYS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "niche/displays"));

    private HomeCollections() {}

    /** Called by {@link Houses} after a rescan of {@code owner}'s found home. */
    static void review(ServerPlayer owner, ServerLevel level, HouseData.House h) {
        if (h.bounds.length < 6) return;
        BlockPos min = new BlockPos(h.bounds[0], h.bounds[1], h.bounds[2]);
        BlockPos max = new BlockPos(h.bounds[3], h.bounds[4], h.bounds[5]);
        hoard(owner, ExileServices.stockpiles().contents(level, min, max));
        curate(owner, level, new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1));
    }

    /** Hoarding: the biggest single stock, as a doubling step past 64; pays a step never reached before. */
    public static void hoard(ServerPlayer owner, Map<ResourceLocation, Long> contents) {
        var hoards = new CompoundTag();
        contents.forEach((item, count) -> {
            if (count >= HOARD_FROM) hoards.putBoolean(item.toString(), true);
        });
        NicheActs.memo(owner).put("hoardGoods", hoards);
        long most = contents.values().stream().mapToLong(Long::longValue).max().orElse(0);
        if (most < HOARD_FROM) return;
        int step = 63 - Long.numberOfLeadingZeros(most / HOARD_FROM);   // 64 -> 0, 128 -> 1, 256 -> 2, ...
        CompoundTag memo = NicheActs.memo(owner);
        int best = memo.contains(BEST) ? memo.getInt(BEST) : -1;
        if (step <= best) return;
        memo.putInt(BEST, step);
        NicheActs.credit(owner, NicheActs.HOARD, null, step);
    }

    /** A shop can price the owner's stock without loading or scanning their home. */
    public static boolean stockpiled(ServerPlayer p, ResourceLocation item) {
        var home = HouseData.get(p.server).of(com.cybersicilian.exile_core.character.Characters.id(p));
        return home != null && home.found() && NicheActs.memo(p).getCompound("hoardGoods").getBoolean(item.toString());
    }

    /** Curating: each kind of thing on show inside the home, the first time it appears there. */
    public static void curate(ServerPlayer owner, ServerLevel level, AABB home) {
        curate(owner, level, home, state -> state.is(DISPLAYS));
    }

    /** {@link #curate(ServerPlayer, ServerLevel, AABB)}, with the blocks that count as displays given. */
    public static void curate(ServerPlayer owner, ServerLevel level, AABB home, Predicate<BlockState> displays) {
        CompoundTag memo = NicheActs.memo(owner);
        ListTag seen = memo.getList(CURATED, Tag.TAG_STRING);
        int fresh = 0;
        List<Exhibit> current = exhibits(level, home, displays);
        memo.putInt("displayKinds", (int) current.stream().map(Exhibit::key).distinct().count());
        for (Exhibit e : current) {
            if (fresh >= MAX_NEW_PER_SCAN || seen.size() >= MAX_CURATED) break;
            if (seen.contains(StringTag.valueOf(e.key()))) continue;
            seen.add(StringTag.valueOf(e.key()));
            fresh++;
            NicheActs.credit(owner, NicheActs.CURATE, e.subject(), 0);
        }
        memo.put(CURATED, seen);
    }

    /** One kind on show: an item by its id, a creature as {@code creature/<entity type>}. */
    record Exhibit(String key, ResourceLocation subject) {}

    /**
     * What is on show in {@code home}: items in frames, and what display blocks hold (a pedestal's or shelf's item, a
     * jar's bug, a tank's fish; {@link ShownThings}). Only loaded chunks are read.
     */
    static List<Exhibit> exhibits(ServerLevel level, AABB home, Predicate<BlockState> displays) {
        List<Exhibit> out = new ArrayList<>();
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, home)) item(out, frame.getItem());
        int x0 = Mth.floor(home.minX) >> 4, x1 = Mth.floor(home.maxX) >> 4;
        int z0 = Mth.floor(home.minZ) >> 4, z1 = Mth.floor(home.maxZ) >> 4;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!home.contains(Vec3.atCenterOf(be.getBlockPos())) || !displays.test(be.getBlockState())) continue;
                    ShownThings.Shown shown = ShownThings.of(be);
                    shown.items().forEach(s -> item(out, s));
                    shown.creatures().forEach(c -> out.add(new Exhibit(CREATURE + c, c)));
                }
            }
        }
        return out;
    }

    /** Use the same subjects for the home review and a curator looking for duplicate frames. */
    public static String displayKey(ItemStack shown) {
        return shown.isEmpty() ? "" : exhibit(shown).key();
    }

    private static Exhibit exhibit(ItemStack shown) {
        var resident = com.cybersicilian.exile_core.skills.Diorama.subject(shown);
        if (resident != null) return new Exhibit(CREATURE + resident, resident);
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(shown.getItem());
        return new Exhibit(id.toString(), id);
    }

    private static void item(List<Exhibit> out, ItemStack shown) {
        if (!shown.isEmpty()) out.add(exhibit(shown));
    }
}
