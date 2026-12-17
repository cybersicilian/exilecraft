package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.Skill;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Finds the {@link Workable} at a spot: a block entity that is a {@link Workable.Station}, else the first
 * registered {@code Workable} whose block matches. Any mod registers its block-entity-less stations here, during
 * mod construction or common setup.
 */
public final class Workables {
    private record Entry(Predicate<BlockState> matches, Workable workable) {}

    private static final List<Entry> REGISTERED = new CopyOnWriteArrayList<>();

    private Workables() {}

    /** A station without a block entity, by its block (a deferred holder is fine: it is read only when looked up). */
    public static void register(Supplier<? extends Block> block, Workable workable) {
        REGISTERED.add(new Entry(s -> s.is(block.get()), workable));
    }

    /** Every block in a tag works the same way. */
    public static void register(TagKey<Block> tag, Workable workable) {
        REGISTERED.add(new Entry(s -> s.is(tag), workable));
    }

    /** The station at {@code pos}, if there is one. */
    public static Optional<Workable> at(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof Workable.Station station) return Optional.of(of(station));
        BlockState state = level.getBlockState(pos);
        for (Entry e : REGISTERED) if (e.matches().test(state)) return Optional.of(e.workable());
        return Optional.empty();
    }

    /**
     * Whether a station stands at {@code pos}, on either side: the post's view asks it to tell a station click from a
     * move order. The same lookup as {@link #at}, without needing a server level.
     */
    public static boolean is(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof Workable.Station) return true;
        BlockState state = level.getBlockState(pos);
        for (Entry e : REGISTERED) if (e.matches().test(state)) return true;
        return false;
    }

    /** Whether a block is a station by itself, with no block entity to ask. */
    private static boolean registered(BlockState state) {
        for (Entry e : REGISTERED) if (e.matches().test(state)) return true;
        return false;
    }

    /**
     * Every station within {@code radius} across and {@code height} up or down of {@code center}, in loaded chunks. Reads
     * the chunks' block entities and only the sections whose palette names a station block, not every block of the box.
     */
    public static List<BlockPos> near(ServerLevel level, BlockPos center, int radius, int height) {
        List<BlockPos> out = new java.util.ArrayList<>();
        int x0 = center.getX() - radius, x1 = center.getX() + radius, z0 = center.getZ() - radius, z1 = center.getZ() + radius;
        int y0 = Math.max(level.getMinBuildHeight(), center.getY() - height), y1 = Math.min(level.getMaxBuildHeight() - 1, center.getY() + height);
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
            net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            chunk.getBlockEntities().forEach((p, be) -> {
                if (be instanceof Workable.Station && p.getX() >= x0 && p.getX() <= x1 && p.getZ() >= z0 && p.getZ() <= z1
                        && p.getY() >= y0 && p.getY() <= y1) out.add(p.immutable());
            });
            for (int sy = y0 >> 4; sy <= y1 >> 4; sy++) {
                net.minecraft.world.level.chunk.LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                if (section.hasOnlyAir() || !section.maybeHas(Workables::registered)) continue;
                BlockPos lo = new BlockPos(Math.max(x0, cx << 4), Math.max(y0, sy << 4), Math.max(z0, cz << 4));
                BlockPos hi = new BlockPos(Math.min(x1, (cx << 4) + 15), Math.min(y1, (sy << 4) + 15), Math.min(z1, (cz << 4) + 15));
                for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
                    if (registered(section.getBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15))
                            && !(chunk.getBlockEntity(p) instanceof Workable.Station)) out.add(p.immutable());
                }
            }
        }
        return out;
    }

    /** A block entity station as a {@link Workable}; it re-reads the block entity at the spot on every call. */
    private static Workable of(Workable.Station station) {
        return new Workable() {
            @Override public Step next(ServerLevel level, BlockPos pos) {
                return here(level, pos).map(Workable.Station::next).orElse(new Step.Blocked(List.of()));
            }

            @Override public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
                return here(level, pos).map(s -> s.offer(who, held)).orElse(false);
            }

            @Override public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
                return here(level, pos).map(s -> s.stroke(who, tool)).orElse(false);
            }

            @Override public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
                return here(level, pos).map(s -> s.take(who)).orElse(ItemStack.EMPTY);
            }

            @Override public Optional<Skill> skill() { return station.skill(); }

            @Override public int strokeTicks() { return station.strokeTicks(); }
        };
    }

    private static Optional<Workable.Station> here(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Workable.Station s ? Optional.of(s) : Optional.empty();
    }
}
