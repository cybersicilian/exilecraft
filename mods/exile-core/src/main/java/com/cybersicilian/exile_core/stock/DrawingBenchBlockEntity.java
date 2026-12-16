package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.work.CrankInventory;
import com.cybersicilian.exile_core.work.CrankedBlockEntity;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The crank drawing bench's feed and tray ({@link DrawingBenchBlock}). Slot 0 holds the stock waiting at the rolls, up
 * to {@link Stock#CRANK_BENCH}'s batch; slots 1 to 4 are the tray. Each {@link Stock#CRANK_BENCH} turns of the crank
 * take one piece through: an ingot through the hand rolls into the press's plate, a plate through the drawing die into
 * the rolling mill's wire ({@link #made}). A piece is only worked when the tray has room for what it gives, so nothing
 * is lost. Turns in progress are saved.
 */
@KeepsState.Exempt("Its stock and tray spill when broken; turns in progress are a moment's work, and it has no settings.")
public final class DrawingBenchBlockEntity extends CrankedBlockEntity implements Workable.Station, Tell {
    /** Calories a piece costs a player at the crank: less than by hand, the crank does the pulling. */
    static final double CALORIES = 1.5;
    static final double XP = 1.0;
    /** Where a piece goes in and comes out, and the height the rolls meet at, in texels. */
    private static final float FEED_Z = 12, OUT_Z = 4, NIP = 11.5f;
    private int turns;
    private final CrankInventory inventory = new CrankInventory(Stock.CRANK_BENCH.batch(),
            stack -> level instanceof ServerLevel sl && !made(sl, stack).isEmpty(), slot -> {
                setChanged();
                contents();
                if (slot == 0) showLoad();
            });

    public DrawingBenchBlockEntity(BlockPos pos, BlockState state) {
        super(StockRegistry.DRAWING_BENCH_BE.get(), pos, state, 0);
    }

    public IItemHandler access() { return inventory.access(); }

    boolean hasStock() { return !inventory.input().isEmpty(); }

    /** What one piece gives on the bench: an ingot rolls to a plate, a plate draws to wire; empty when neither. */
    static ItemStack made(ServerLevel level, ItemStack piece) {
        if (piece.is(Tags.Items.INGOTS)) return MetalStock.at(MetalStock.pressed(level, piece), Stock.CRANK_BENCH);
        if (piece.is(MetalStock.PLATES)) return MetalStock.at(MetalStock.rolled(level, piece), Stock.CRANK_BENCH);
        return ItemStack.EMPTY;
    }

    @Override
    public Step next() {
        Optional<ItemStack> out = inventory.firstOutput();
        if (out.isPresent() && (!hasStock() || !roomFor(inventory.input()))) return new Step.Take(out.get());
        if (!hasStock()) {
            return Step.Load.batchOf("ingots or plates", s -> level instanceof ServerLevel sl && !made(sl, s).isEmpty(),   // a stack a haul (#2818)
                    Stock.CRANK_BENCH.batch(), MetalStock.ingotSample()).oneKind();   // one metal a haul (#2827)
        }
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = inventory.feed(in.copy());
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    /** One turn of the crank; false when the feed is empty or the tray can't take what the next piece gives. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl) || !hasStock()) return false;
        ItemStack piece = inventory.input();
        if (!roomFor(piece)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
            return false;
        }
        turns += Swing.stroke(who, worldPosition, strokeTicks(), Skill.SMITHING, WorkBeat.CRANK, "smithy");
        turned();
        setChanged();
        ItemStack out = made(sl, piece);
        sl.playSound(null, worldPosition, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.7f, 0.6f + 0.3f * Math.min(1f, turns / (float) Stock.CRANK_BENCH.strokes()));
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.2f, 0.8f);
        motes(sl, ParticleTypes.CRIT, 2, 8, 11.5, 6.5, 0.12, 0.03);   // scale off the rolls
        if (turns < Stock.CRANK_BENCH.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Stock.CRANK_BENCH.progress(done), out));
            return true;
        }
        // a stroke in a full swing ({@link Swing}) may finish more than one
        Optional<ServerPlayer> player = who.asPlayer().filter(p -> !(p instanceof FakePlayer));
        while (turns >= Stock.CRANK_BENCH.strokes() && hasStock() && roomFor(inventory.input())) {
            if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
                Cue.spent(player.get());   // the last turn waits for a meal
                break;
            }
            turns -= Stock.CRANK_BENCH.strokes();
            inventory.consumeInput();
            intoTray(out.copy());
            Cue.done(sl, worldPosition);
            player.ifPresent(p -> ExileXp.award(p, Skill.SMITHING, XP));
        }
        turns = hasStock() ? Math.min(turns, Stock.CRANK_BENCH.strokes() - 1) : 0;
        worked();
        return true;
    }

    /** Takes the tray's first stack, for a worker. */
    @Override
    public ItemStack take(Worker who) {
        return inventory.take();
    }

    /** Hands a player everything in the tray; false when it is empty. */
    boolean handOut(Worker who) {
        boolean any = false;
        for (ItemStack s = take(who); !s.isEmpty(); s = take(who)) {
            who.receive(s);
            any = true;
        }
        return any;
    }

    @Override public Optional<Skill> skill() { return Optional.of(Skill.SMITHING); }

    @Override public int strokeTicks() { return 12; }

    /** Whether the tray takes all one more piece gives. */
    private boolean roomFor(ItemStack piece) {
        if (!(level instanceof ServerLevel sl)) return false;
        ItemStack out = made(sl, piece);
        if (out.isEmpty()) return false;
        return inventory.canFit(List.of(out));
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = inventory.storeOutput(stack);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the bench is being broken
        boolean loaded = hasStock();
        if (state.hasProperty(DrawingBenchBlock.LOADED) && state.getValue(DrawingBenchBlock.LOADED) != loaded) {
            level.setBlock(worldPosition, state.setValue(DrawingBenchBlock.LOADED, loaded), 3);
        }
    }

    // --- how it looks ({@link CrankedBlockEntity}) ---

    @Override protected double done() { return Math.min(1, turns / (double) Stock.CRANK_BENCH.strokes()); }

    /** The piece lying at the rolls, and the rest of the stack behind it. */
    @Override
    protected void feed(List<Shown> out) {
        ItemStack stock = inventory.input();
        if (stock.isEmpty()) return;
        out.add(new Shown(stock.copyWithCount(1), 8, NIP, FEED_Z, 90, 0, 0, 0.3f));
        for (int i = 0; i < 3 && stock.getCount() > 1 + i * 8; i++) {
            out.add(new Shown(stock.copyWithCount(1), 4, 9.3f + 0.5f * i, 13.5f, 90, 0, 30 * i, 0.3f));
        }
    }

    /** The piece goes through between the rolls as the crank turns, and comes out over the tray. */
    @Override
    public List<Shown> shown(double now) {
        List<Shown> still = shown();
        if (!hasStock()) return still;
        List<Shown> out = new ArrayList<>(still);
        Shown in = still.getFirst();
        float z = Mth.lerp(parts.forward(CUT, 24, now), FEED_Z, OUT_Z);
        out.set(0, new Shown(in.stack(), in.x(), in.y(), z, in.xRot(), in.yRot(), in.zRot(), in.scale()));
        return out;
    }

    @Override protected List<ItemStack> tray() { return inventory.outputs(); }

    @Override protected Vec3 trayFloor() { return new Vec3(8, 3, 1.75); }

    /** Drops everything when the bench is broken. */
    void spill() {
        if (level == null) return;
        inventory.spill(stack -> Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, stack));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        inventory.save(tag, registries);
        tag.putInt("turns", turns);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.load(tag, registries);
        turns = tag.getInt("turns");
    }

    /** The sneak-look slip (layer 4): turns of the crank against the turns a piece takes. */
    @Override
    public List<Tell.Figure> figures() {
        ItemStack piece = inventory.input();
        if (piece.isEmpty()) return List.of();
        return List.of(new Tell.Figure(Tell.Figure.COUNT, piece.copyWithCount(1),
                Component.literal(turns + "/" + Stock.CRANK_BENCH.strokes())));
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack piece = inventory.input();
        if (piece.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Stock.CRANK_BENCH.progress(turns), made(sl, piece));
    }
}
