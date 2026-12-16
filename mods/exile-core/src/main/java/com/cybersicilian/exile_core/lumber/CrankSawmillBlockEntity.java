package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Lumber;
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
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The crank sawmill's carriage and tray ({@link CrankSawmillBlock}). Slot 0 holds the logs waiting on the carriage,
 * up to {@link Lumber#CRANK_SAWMILL}'s batch; slots 1 to 4 are the tray. Each {@link Lumber#CRANK_SAWMILL} turns of
 * the crank rip one log into planks at the mill's yield and sawdust ({@link Sawing}). A log is only sawn when the tray
 * has room for all it gives, so nothing is lost. Turns in progress are saved.
 */
@KeepsState.Exempt("Its logs and tray spill when broken; turns in progress are a moment's work, and it has no settings.")
public final class CrankSawmillBlockEntity extends CrankedBlockEntity implements Workable.Station, Tell {
    /** Calories a log costs a player at the crank: less than at the sawhorse, the crank does the pulling. */
    static final double CALORIES = 2;
    static final double XP = 1.5;
    private int turns;
    private final CrankInventory inventory = new CrankInventory(Lumber.CRANK_SAWMILL.batch(),
            stack -> level instanceof ServerLevel sl && Sawing.saws(sl, stack), slot -> {
                setChanged();
                contents();
                if (slot == 0) showLoad();
            });

    public CrankSawmillBlockEntity(BlockPos pos, BlockState state) {
        super(LumberRegistry.CRANK_SAWMILL_BE.get(), pos, state, 0);
    }

    public IItemHandler access() { return inventory.access(); }

    boolean hasLogs() { return !inventory.input().isEmpty(); }

    @Override
    public Step next() {
        Optional<ItemStack> out = inventory.firstOutput();
        if (out.isPresent() && (!hasLogs() || !roomFor(inventory.input()))) return new Step.Take(out.get());
        if (!hasLogs()) return Step.Load.batchOf("logs", Sawing::isLog, Lumber.CRANK_SAWMILL.batch(), new ItemStack(Blocks.OAK_LOG)).oneKind();   // a carriage-load of one wood a haul (#2818, #2827)
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = inventory.feed(in.copy());
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    /** One turn of the crank; false when the carriage is empty or the tray can't take what the next log gives. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl) || !hasLogs()) return false;
        ItemStack log = inventory.input();
        if (!roomFor(log)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
            return false;
        }
        turns += Swing.stroke(who, worldPosition, strokeTicks(), Skill.LOGGING, WorkBeat.CRANK, "lumber");
        turned();
        setChanged();
        ItemStack planks = Sawing.planks(sl, log, Lumber.CRANK_SAWMILL);
        sl.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6f, 0.7f + 0.3f * Math.min(1f, turns / (float) Lumber.CRANK_SAWMILL.strokes()));
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25f, 0.6f);
        if (log.getItem() instanceof BlockItem block) {
            double cut = 12 - 8 * done();   // out of the cut, both ends of it
            motes(sl, new BlockParticleOption(ParticleTypes.BLOCK, block.getBlock().defaultBlockState()), 4, 8, cut, 5, 0.06, 0.05);
            motes(sl, new BlockParticleOption(ParticleTypes.FALLING_DUST, block.getBlock().defaultBlockState()), 3, 8, 4, 13.5, 0.1, 0);
        }
        if (turns < Lumber.CRANK_SAWMILL.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Lumber.CRANK_SAWMILL.progress(done), planks));
            return true;
        }
        // a stroke in a full swing ({@link Swing}) may finish more than one
        Optional<ServerPlayer> player = who.asPlayer().filter(p -> !(p instanceof FakePlayer));
        while (turns >= Lumber.CRANK_SAWMILL.strokes() && hasLogs() && roomFor(inventory.input())) {
            if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
                Cue.spent(player.get());   // the last turn waits for a meal
                break;
            }
            turns -= Lumber.CRANK_SAWMILL.strokes();
            inventory.consumeInput();
            for (ItemStack made : made(planks.copy())) intoTray(made);
            Cue.done(sl, worldPosition);
            player.ifPresent(p -> ExileXp.award(p, Skill.LOGGING, XP));
        }
        turns = hasLogs() ? Math.min(turns, Lumber.CRANK_SAWMILL.strokes() - 1) : 0;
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

    @Override public Optional<Skill> skill() { return Optional.of(Skill.LOGGING); }

    @Override public int strokeTicks() { return 12; }

    private static List<ItemStack> made(ItemStack planks) {
        ItemStack dust = Sawing.sawdust(Lumber.CRANK_SAWMILL.byproducts());
        return dust.isEmpty() ? List.of(planks) : List.of(planks, dust);
    }

    /** Whether the tray takes all one more log gives. */
    private boolean roomFor(ItemStack log) {
        if (!(level instanceof ServerLevel sl)) return false;
        return inventory.canFit(made(Sawing.planks(sl, log, Lumber.CRANK_SAWMILL)));
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = inventory.storeOutput(stack);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the mill is being broken
        boolean loaded = hasLogs();
        if (state.hasProperty(CrankSawmillBlock.LOADED) && state.getValue(CrankSawmillBlock.LOADED) != loaded) {
            level.setBlock(worldPosition, state.setValue(CrankSawmillBlock.LOADED, loaded), 3);
        }
    }

    // --- how it looks ({@link CrankedBlockEntity}) ---

    @Override protected double done() { return Math.min(1, turns / (double) Lumber.CRANK_SAWMILL.strokes()); }

    /** The log in the saw, its grain along the carriage. */
    @Override
    protected void feed(List<Shown> out) {
        if (hasLogs()) out.add(new Shown(inventory.input().copyWithCount(1), 8, 8, 9.5f, 90, 0, 0, 1));
    }

    @Override protected List<ItemStack> tray() { return inventory.outputs(); }

    @Override protected Vec3 trayFloor() { return new Vec3(8, 3, 1.75); }

    /** Drops everything when the mill is broken. */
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

    /** The sneak-look slip (layer 4): turns of the crank against the turns a batch takes. */
    @Override
    public java.util.List<Tell.Figure> figures() {
        ItemStack log = inventory.input();
        if (log.isEmpty()) return java.util.List.of();
        return java.util.List.of(new Tell.Figure(Tell.Figure.COUNT, log.copyWithCount(1),
                net.minecraft.network.chat.Component.literal(turns + "/" + Lumber.CRANK_SAWMILL.strokes())));
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack log = inventory.input();
        if (log.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Lumber.CRANK_SAWMILL.progress(turns), Sawing.planks(sl, log, Lumber.CRANK_SAWMILL));
    }
}
