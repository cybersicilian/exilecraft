package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.cue.Handed;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.Turned;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A hand-cranked station as it looks (docs/station-work.md § What a station shows): a crank that everything else is
 * geared to, the work going down under the tool, and the real things in its feed and tray. The station says when
 * ({@link #turned}, {@link #contents}) and what ({@link #feed}, {@link #tray}); part/client {@code HandWorks} draws it.
 */
public abstract class CrankedBlockEntity extends BlockEntity implements Moves, Shows {
    /** The crank, once round a stroke; how far the piece in work is done; how full the tray is. A station's own parts follow. */
    public static final int CRANK = 0, CUT = 1, TRAY = 2, OWN = 3;
    /** This many in the tray and it looks full. */
    private static final float FULL = 48;
    /** A tray's stack lies in a heap of one to four, by how many it is; blocks, in one or two. */
    private static final int[] HEAP = {1, 8, 24, 48}, BLOCKS = {1, 24};
    private static final float LYING = 0.3f, APART = 3.2f;
    /** A block drawn this small is this many texels a side. */
    private static final float SMALL = 0.35f, SIDE = 2.8f;

    protected final PartState parts;
    /** Client: what is drawn in it, until the server sends something new. */
    @Nullable private List<Shown> shown;

    protected CrankedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int own) {
        super(type, pos, state);
        parts = new PartState(OWN + own);
    }

    /** Adds what waits in the feed, where it lies. */
    protected abstract void feed(List<Shown> out);

    /** What lies in the tray. */
    protected abstract List<ItemStack> tray();

    /** Takes the tray's first stack; empty when there is none. */
    public abstract ItemStack take(Worker who);

    /** Where the tray's floor is, in texels facing north: its middle and its height. */
    protected abstract Vec3 trayFloor();

    /** How far the piece in work is done, 0 to 1. */
    protected abstract double done();

    /** A reservation lasts only until the next turn or change of feed. */
    private static final String RESERVED = "exile_workpiece";

    public final boolean inProgress() {
        return done() > 0 && done() < 1 && this instanceof Workable.Station station
                && station.next() instanceof Step.Stroke stroke && stroke.needsNoTool();
    }

    public final void reserve(java.util.UUID job) {
        getPersistentData().putUUID(RESERVED, job);
        setChanged();
    }

    public final boolean reserved(java.util.UUID job) {
        return getPersistentData().hasUUID(RESERVED) && job.equals(getPersistentData().getUUID(RESERVED));
    }

    /** One stroke counted: the crank goes round and the work stands where {@link #done} says. */
    protected final void turned() {
        parts.pulse(this, CRANK);
        worked();
    }

    /** The piece in work changed with no stroke: it is finished, or another one's turn has come. */
    protected final void worked() { getPersistentData().remove(RESERVED); parts.set(this, CUT, (float) done()); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) parts.rest(CUT, (float) done()).rest(TRAY, full());
    }

    /** Something went in or came out: every client near sees it. */
    protected final void contents() {
        if (level == null || level.isClientSide()) return;
        getPersistentData().remove(RESERVED);
        parts.set(this, TRAY, full());
        BlockState state = level.getBlockState(worldPosition);
        if (state.is(getBlockState().getBlock())) level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    /** Hands {@code who} everything in the tray, flying from where it lay to their hand; false when it is empty. */
    public final boolean handOut(Worker who) {
        List<Shown> lay = new ArrayList<>();
        heaps(lay);
        boolean any = false;
        for (ItemStack s = take(who); !s.isEmpty(); s = take(who)) {
            who.receive(s);
            any = true;
        }
        if (any) Handed.fly(who.body(), worldPosition, getBlockState(), lay);
        return any;
    }

    private float full() {
        int count = 0;
        for (ItemStack stack : tray()) count += stack.getCount();
        return Math.min(1, count / FULL);
    }

    /** Throws {@code count} of a particle up from a place on the station, in texels facing north. */
    protected final void motes(ServerLevel sl, ParticleOptions what, int count, double x, double y, double z, double spread, double speed) {
        Vec3 at = Turned.spot(worldPosition, getBlockState(), x, y, z);
        sl.sendParticles(what, at.x, at.y, at.z, count, spread, spread / 3, spread, speed);
    }

    // --- what the client draws ------------------------------------------------------------------------------------------

    @Override
    public final PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public final List<Shown> shown() {
        if (shown != null) return shown;
        List<Shown> out = new ArrayList<>();
        feed(out);
        heaps(out);
        return shown = List.copyOf(out);
    }

    /** Each stack of the tray side by side, a few of it on top of one another. */
    private void heaps(List<Shown> out) {
        List<ItemStack> tray = tray();
        Vec3 floor = trayFloor();
        float x = (float) floor.x - APART * (tray.size() - 1) / 2f;
        for (ItemStack stack : tray) {
            ItemStack one = stack.copyWithCount(1);
            boolean block = stack.getItem() instanceof BlockItem;
            for (int i = 0; block && i < BLOCKS.length && stack.getCount() >= BLOCKS[i]; i++) {
                out.add(new Shown(one, x, (float) floor.y + SIDE * (i + 0.5f), (float) floor.z, 0, 0, 0, SMALL));
            }
            for (int i = 0; !block && i < HEAP.length && stack.getCount() >= HEAP[i]; i++) {
                out.add(new Shown(one, x, (float) floor.y + 0.3f + 0.4f * i, (float) floor.z, 90, 0, 25 * i, LYING));
            }
            x += APART;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        parts.write(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("parts")) parts.read(tag);
        shown = null;
    }
}
