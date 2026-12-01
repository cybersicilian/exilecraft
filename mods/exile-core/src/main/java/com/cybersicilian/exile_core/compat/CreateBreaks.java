package com.cybersicilian.exile_core.compat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Create's machine breaks, per level (#1274). Create pops a kinetic block ({@code Level.destroyBlock(pos, true)} in
 * {@code RotationPropagator.propagateNewSource}) when it spins past the speed limit, flickers, or two sources conflict;
 * {@code mixin.compat.create.RotationPropagatorMixin} records each pop here, so Field Repair can wrench the block back
 * and Percussive Maintenance can thump it back (#1275). Also holds Overclock's marks: one machine per player that runs
 * past the speed limit without popping, for twice its stress. Vanilla types only, so the mixins can call it freely.
 */
public final class CreateBreaks extends SavedData {
    static final String NAME = "exile_core_create_breaks";
    /** How long a broken machine stays repairable: three days. */
    public static final long KEEP_TICKS = 3 * 24000L;
    /** Broken machines a level remembers; the oldest are forgotten first. */
    static final int MAX_BROKEN = 512;

    /** A popped machine: the block state it had and the game time it broke. */
    public record Broken(BlockState state, long time) {}

    private final Map<BlockPos, Broken> broken = new LinkedHashMap<>();
    private final Map<UUID, BlockPos> overclocks = new LinkedHashMap<>();

    public static CreateBreaks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CreateBreaks::new, CreateBreaks::load, null), NAME);
    }

    /** Mixin hook: Create popped the machine at {@code pos}, which was {@code state}. */
    public static void popped(Level level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl && !state.isAir()) get(sl).record(pos.immutable(), state, sl.getGameTime());
    }

    /** Mixin hook: whether the machine at {@code pos} is overclocked. False on the client. */
    public static boolean overclocked(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return false;
        CreateBreaks b = get(sl);
        return !b.overclocks.isEmpty() && b.overclocks.containsValue(pos);
    }

    void record(BlockPos pos, BlockState state, long time) {
        broken.remove(pos);
        broken.put(pos, new Broken(state, time));
        while (broken.size() > MAX_BROKEN) {
            broken.remove(broken.keySet().iterator().next());
        }
        setDirty();
        dropOverclockAt(pos);   // a machine popped by flicker or a conflict loses its overclock
    }

    /** The machine Create broke at {@code pos} within {@link #KEEP_TICKS}, if any. */
    public Optional<Broken> broken(BlockPos pos, long now) {
        Broken b = broken.get(pos);
        if (b != null && now - b.time() > KEEP_TICKS) {
            broken.remove(pos);
            setDirty();
            return Optional.empty();
        }
        return Optional.ofNullable(b);
    }

    /** Forgets the broken machine at {@code pos} (it was put back). */
    public void mend(BlockPos pos) {
        if (broken.remove(pos) != null) setDirty();
    }

    /** The machine {@code player} has overclocked in this level, if any. */
    public Optional<BlockPos> overclock(UUID player) { return Optional.ofNullable(overclocks.get(player)); }

    /** Sets (or, with null, clears) {@code player}'s overclocked machine; returns the one it replaced. */
    public Optional<BlockPos> setOverclock(UUID player, BlockPos pos) {
        BlockPos old = pos == null ? overclocks.remove(player) : overclocks.put(player, pos.immutable());
        if (old != null || pos != null) setDirty();
        return Optional.ofNullable(old);
    }

    /** Clears any overclock on {@code pos} (its block was broken). */
    public void dropOverclockAt(BlockPos pos) {
        if (!overclocks.isEmpty() && overclocks.values().removeIf(pos::equals)) setDirty();
    }

    static CreateBreaks load(CompoundTag tag, HolderLookup.Provider provider) {
        CreateBreaks c = new CreateBreaks();
        var blocks = provider.lookupOrThrow(Registries.BLOCK);
        ListTag list = tag.getList("broken", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            c.broken.put(BlockPos.of(e.getLong("pos")), new Broken(NbtUtils.readBlockState(blocks, e.getCompound("state")), e.getLong("time")));
        }
        ListTag marks = tag.getList("overclocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < marks.size(); i++) {
            CompoundTag e = marks.getCompound(i);
            c.overclocks.put(e.getUUID("player"), BlockPos.of(e.getLong("pos")));
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        broken.forEach((pos, b) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("pos", pos.asLong());
            e.put("state", NbtUtils.writeBlockState(b.state()));
            e.putLong("time", b.time());
            list.add(e);
        });
        tag.put("broken", list);
        ListTag marks = new ListTag();
        overclocks.forEach((player, pos) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("player", player);
            e.putLong("pos", pos.asLong());
            marks.add(e);
        });
        tag.put("overclocks", marks);
        return tag;
    }
}
