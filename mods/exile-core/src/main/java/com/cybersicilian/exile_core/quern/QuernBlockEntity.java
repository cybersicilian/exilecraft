package com.cybersicilian.exile_core.quern;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Grain;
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
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The quern's eye and tray ({@link QuernBlock}). Slot 0 holds the grain waiting in the eye, up to {@link Grain#QUERN}'s
 * batch; slots 1 to 4 are the tray. Each {@link Grain#QUERN} turns of the handle grind one grain into meal
 * ({@link Grinding#ground}). A grain is only ground when the tray has room for what it gives, so nothing is lost. Turns
 * in progress are saved. The pattern is the crank stamp mill's ({@code dressing.CrankStampMillBlockEntity}), with grain
 * for ore.
 */
@KeepsState.Exempt("Its grain and tray spill when broken; turns in progress are a moment's work, and it has no settings.")
public final class QuernBlockEntity extends CrankedBlockEntity implements Workable.Station, Tell {
    /** Calories a grain costs a player at the handle: less than the pestle's, the stone does the work. */
    static final double CALORIES = 1;
    static final double XP = 0.5;
    private int turns;
    private final CrankInventory inventory = new CrankInventory(Grain.QUERN.batch(),
            stack -> level instanceof ServerLevel sl && Grinding.grinds(sl, stack), slot -> {
                setChanged();
                contents();
                if (slot == 0) showLoad();
            });

    public QuernBlockEntity(BlockPos pos, BlockState state) {
        super(QuernRegistry.QUERN_BE.get(), pos, state, 0);
    }

    public IItemHandler access() { return inventory.access(); }

    boolean hasGrain() { return !inventory.input().isEmpty(); }

    @Override
    public Step next() {
        Optional<ItemStack> out = inventory.firstOutput();
        if (out.isPresent() && (!hasGrain() || !roomFor(inventory.input()))) return new Step.Take(out.get());
        if (!hasGrain()) return Step.Load.batchOf("grain", Grinding::isGrain, Grain.QUERN.batch(), new ItemStack(Items.WHEAT)).oneKind();   // an eye-load of one grain a haul
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = inventory.feed(in.copy());
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        return true;
    }

    /** One turn of the handle; false when the eye is empty or the tray can't take what the next grain gives. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl) || !hasGrain()) return false;
        ItemStack grain = inventory.input();
        if (!roomFor(grain)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
            return false;
        }
        turns += Swing.stroke(who, worldPosition, strokeTicks(), Skill.COOKING, WorkBeat.CRANK, "quern");
        turned();
        setChanged();
        ItemStack meal = Grinding.ground(sl, grain, Grain.QUERN);
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5f, 0.6f + 0.2f * Math.min(1f, turns / (float) Grain.QUERN.strokes()));
        motes(sl, new ItemParticleOption(ParticleTypes.ITEM, meal.copyWithCount(1)), 4, 8, 5.5, 2, 0.04, 0.01);   // down the spout
        motes(sl, new ItemParticleOption(ParticleTypes.ITEM, meal.copyWithCount(1)), 3, 8, 9, 9, 0.3, 0.02);
        if (turns < Grain.QUERN.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Grain.QUERN.progress(done), meal));
            return true;
        }
        // a stroke in a full swing ({@link Swing}) may finish more than one
        Optional<ServerPlayer> player = who.asPlayer().filter(p -> !(p instanceof FakePlayer));
        while (turns >= Grain.QUERN.strokes() && hasGrain() && roomFor(inventory.input())) {
            if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
                Cue.spent(player.get());   // the last turn waits for a meal
                break;
            }
            turns -= Grain.QUERN.strokes();
            inventory.consumeInput();
            intoTray(meal.copy());
            Cue.done(sl, worldPosition);
            player.ifPresent(p -> ExileXp.award(p, Skill.COOKING, XP));
        }
        turns = hasGrain() ? Math.min(turns, Grain.QUERN.strokes() - 1) : 0;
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

    @Override public Optional<Skill> skill() { return Optional.of(Skill.COOKING); }

    @Override public int strokeTicks() { return 12; }

    /** Whether the tray takes what one more grain gives. */
    private boolean roomFor(ItemStack grain) {
        if (!(level instanceof ServerLevel sl)) return false;
        return inventory.canFit(List.of(Grinding.ground(sl, grain, Grain.QUERN)));
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = inventory.storeOutput(stack);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the quern is being broken
        boolean loaded = hasGrain();
        if (state.hasProperty(QuernBlock.LOADED) && state.getValue(QuernBlock.LOADED) != loaded) {
            level.setBlock(worldPosition, state.setValue(QuernBlock.LOADED, loaded), 3);
        }
    }

    // --- how it looks ({@link CrankedBlockEntity}) ---

    @Override protected double done() { return Math.min(1, turns / (double) Grain.QUERN.strokes()); }

    /** The grain stands in the eye, heaped higher the more of it there is. */
    @Override
    protected void feed(List<Shown> out) {
        ItemStack grain = inventory.input();
        for (int i = 0; i < 3 && grain.getCount() > i * 8; i++) {
            out.add(new Shown(grain.copyWithCount(1), 8, 12.4f + 0.5f * i, 9, 90, 40 * i, 0, 0.22f));
        }
    }

    @Override protected List<ItemStack> tray() { return inventory.outputs(); }

    @Override protected Vec3 trayFloor() { return new Vec3(8, 1.25, 2); }

    /** Drops everything when the quern is broken. */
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

    /** The sneak-look slip: turns of the handle against the turns a grain takes. */
    @Override
    public List<Tell.Figure> figures() {
        ItemStack grain = inventory.input();
        if (grain.isEmpty()) return List.of();
        return List.of(new Tell.Figure(Tell.Figure.COUNT, grain.copyWithCount(1),
                Component.literal(turns + "/" + Grain.QUERN.strokes())));
    }

    /** Read at rest, while a player looks. */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack grain = inventory.input();
        if (grain.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Grain.QUERN.progress(turns), Grinding.ground(sl, grain, Grain.QUERN));
    }
}
