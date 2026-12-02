package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.ThumpRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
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
 * past the speed limit without popping, for twice its stress. Percussive Maintenance's state too (#1280): each spot's
 * pop before the last (Spite Fix), the spots Fixed It guards from over-speed for a day, and the networks Kick Start
 * keeps turning for a minute (not saved: a kick outlives no restart). Vanilla types only, so the mixins can call it
 * freely.
 */
public final class CreateBreaks extends SavedData {
    static final String NAME = "exile_core_create_breaks";
    /** How long a broken machine stays repairable: three days. */
    public static final long KEEP_TICKS = 3 * 24000L;
    /** Broken machines a level remembers; the oldest are forgotten first. */
    static final int MAX_BROKEN = 512;

    /**
     * A popped machine: the block state it had, the game time it broke and the time it broke before that at the same
     * spot ({@link ThumpRules#NEVER} if it hadn't).
     */
    public record Broken(BlockState state, long time, long prior) {
        /** Spite Fix: it broke twice in a day. */
        public boolean spite() { return ThumpRules.brokeTwiceInADay(prior, time); }
    }

    /** A kick-started network: a member's position (to find it again) and when the kick wears off. */
    private record Kick(BlockPos pos, long until) {}

    private final Map<BlockPos, Broken> broken = new LinkedHashMap<>();
    private final Map<UUID, BlockPos> overclocks = new LinkedHashMap<>();
    /** Each spot's latest pop time, kept after a repair, for Spite Fix. */
    private final Map<BlockPos, Long> lastPop = new LinkedHashMap<>();
    /** Fixed It: spots that can't pop from over-speed until the given time. */
    private final Map<BlockPos, Long> fixed = new LinkedHashMap<>();
    private final Map<Long, Kick> kicks = new HashMap<>();
    /** When each network was last kick-started (not saved, like the kicks). */
    private final Map<Long, Long> kickedAt = new HashMap<>();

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

    /** Mixin hook: whether Create's over-speed test skips the machine at {@code pos}: overclocked, or Fixed It. */
    public static boolean speedExempt(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return false;
        CreateBreaks b = get(sl);
        if (!b.overclocks.isEmpty() && b.overclocks.containsValue(pos)) return true;
        Long until = b.fixed.isEmpty() ? null : b.fixed.get(pos);
        return until != null && sl.getGameTime() < until;
    }

    /** Mixin hook: whether Kick Start keeps network {@code network} turning now. False on the client. */
    public static boolean kicked(Level level, Long network) {
        if (network == null || !(level instanceof ServerLevel sl)) return false;
        CreateBreaks b = get(sl);
        Kick k = b.kicks.isEmpty() ? null : b.kicks.get(network);
        return k != null && sl.getGameTime() < k.until();
    }

    void record(BlockPos pos, BlockState state, long time) {
        Long prior = lastPop.remove(pos);
        lastPop.put(pos, time);
        broken.remove(pos);
        broken.put(pos, new Broken(state, time, prior == null ? ThumpRules.NEVER : prior));
        trim(broken);
        trim(lastPop);
        fixed.remove(pos);      // a machine popped by flicker or a conflict loses Fixed It
        setDirty();
        dropOverclockAt(pos);   // and its overclock
    }

    private static void trim(Map<BlockPos, ?> oldestFirst) {
        while (oldestFirst.size() > MAX_BROKEN) oldestFirst.remove(oldestFirst.keySet().iterator().next());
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

    /** Sweet Spot: the broken spots within {@code reach} blocks of {@code centre} (each axis). */
    public List<BlockPos> brokenNear(BlockPos centre, int reach, long now) {
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<BlockPos, Broken> e : broken.entrySet()) {
            BlockPos p = e.getKey();
            if (now - e.getValue().time() <= KEEP_TICKS && Math.abs(p.getX() - centre.getX()) <= reach
                    && Math.abs(p.getY() - centre.getY()) <= reach && Math.abs(p.getZ() - centre.getZ()) <= reach) out.add(p);
        }
        return out;
    }

    /** Fixed It: the machine at {@code pos} skips Create's over-speed test until {@code until}. */
    public void fix(BlockPos pos, long until) {
        fixed.remove(pos);
        fixed.put(pos.immutable(), until);
        trim(fixed);
        setDirty();
    }

    /** Kick Start: network {@code network}, which has a member at {@code pos}, turns overstressed until {@code until}. */
    public void kick(long network, BlockPos pos, long now, long until) {
        kicks.put(network, new Kick(pos.immutable(), until));
        kickedAt.put(network, now);
        if (kickedAt.size() > 512) kickedAt.values().removeIf(t -> now - t > 24000);
    }

    /** Whether network {@code network} may be kick-started again: never kicked, or at least {@code gap} ticks ago. */
    public boolean mayKick(long network, long now, long gap) {
        Long t = kickedAt.get(network);
        return t == null || now - t >= gap || now < t;
    }

    /** Forgets the kicks that wore off by {@code now}; returns a member position of each, to settle its network. */
    public List<BlockPos> wornOffKicks(long now) {
        if (kicks.isEmpty()) return List.of();
        List<BlockPos> out = new ArrayList<>();
        for (Iterator<Kick> it = kicks.values().iterator(); it.hasNext(); ) {
            Kick k = it.next();
            if (now >= k.until()) { out.add(k.pos()); it.remove(); }
        }
        return out;
    }

    /** The machine the character {@code player} ({@code Characters.id}) has overclocked in this level, if any. */
    public Optional<BlockPos> overclock(UUID player) { return Optional.ofNullable(overclocks.get(player)); }

    /** Every overclocked machine in this level (one per character at most), for their look (#1303). */
    public List<BlockPos> marks() { return overclocks.isEmpty() ? List.of() : List.copyOf(overclocks.values()); }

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
            long prior = e.contains("prior") ? e.getLong("prior") : ThumpRules.NEVER;
            c.broken.put(BlockPos.of(e.getLong("pos")), new Broken(NbtUtils.readBlockState(blocks, e.getCompound("state")), e.getLong("time"), prior));
        }
        readTimes(tag.getList("last_pop", Tag.TAG_COMPOUND), c.lastPop);
        readTimes(tag.getList("fixed", Tag.TAG_COMPOUND), c.fixed);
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
            e.putLong("prior", b.prior());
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
        tag.put("last_pop", writeTimes(lastPop));
        tag.put("fixed", writeTimes(fixed));
        return tag;
    }

    private static void readTimes(ListTag list, Map<BlockPos, Long> into) {
        for (int i = 0; i < list.size(); i++) into.put(BlockPos.of(list.getCompound(i).getLong("pos")), list.getCompound(i).getLong("time"));
    }

    private static ListTag writeTimes(Map<BlockPos, Long> times) {
        ListTag list = new ListTag();
        times.forEach((pos, time) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("pos", pos.asLong());
            e.putLong("time", time);
            list.add(e);
        });
        return list;
    }
}
