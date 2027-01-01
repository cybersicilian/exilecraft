package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Dressing;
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
import com.cybersicilian.exile_core.matter.SpecimenMachines;
import java.util.ArrayList;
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
 * The crank stamp mill's mortar box and tray ({@link CrankStampMillBlock}). Slot 0 holds the raw ore waiting in the box,
 * up to {@link Dressing#CRANK_STAMP_MILL}'s batch; slots 1 to 4 are the tray. Each {@link Dressing#CRANK_STAMP_MILL}
 * turns of the crank stamp one ore into crushed ore ({@link OreDressing#broken}) and a gravel. An ore is only stamped
 * when the tray has room for all it gives, so nothing is lost. Turns in progress are saved. The pattern is the crank
 * sawmill's ({@code lumber.CrankSawmillBlockEntity}), with ore for logs.
 */
@KeepsState.Exempt("Its ore and tray spill when broken; turns in progress are a moment's work, and it has no settings.")
public final class CrankStampMillBlockEntity extends CrankedBlockEntity implements Workable.Station, Tell {
    /** Calories an ore costs a player at the crank: less than at the anvil, the cam does the lifting. */
    static final double CALORIES = 2;
    static final double XP = 1;
    private int turns;
    private final CrankInventory inventory = new CrankInventory(Dressing.CRANK_STAMP_MILL.batch(),
            stack -> level instanceof ServerLevel sl && (SpecimenMachines.sample(stack)
                    ? !SpecimenMachines.grind(sl, stack).isEmpty() : OreDressing.breaks(sl, stack)), slot -> {
                setChanged();
                contents();
                if (slot == 0) showLoad();
            });

    public CrankStampMillBlockEntity(BlockPos pos, BlockState state) {
        super(DressingRegistry.CRANK_STAMP_MILL_BE.get(), pos, state, 0);
    }

    public IItemHandler access() { return inventory.access(); }

    boolean hasOre() { return !inventory.input().isEmpty(); }

    @Override
    public Step next() {
        Optional<ItemStack> out = inventory.firstOutput();
        if (out.isPresent() && (!hasOre() || !roomFor(inventory.input()))) return new Step.Take(out.get());
        if (!hasOre()) return Step.Load.batchOf("raw ore", OreDressing::isRaw, Dressing.CRANK_STAMP_MILL.batch(), new ItemStack(Items.RAW_IRON)).oneKind();   // a box-load of one ore a haul (#2818, #2827)
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = inventory.feed(in.copy());
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    /** One turn of the crank; false when the box is empty or the tray can't take what the next ore gives. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl) || !hasOre()) return false;
        ItemStack ore = inventory.input();
        if (!roomFor(ore)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
            return false;
        }
        turns += Swing.stroke(who, worldPosition, strokeTicks(), Skill.MINING, WorkBeat.CRANK, "dressing");
        turned();
        setChanged();
        ItemStack crushed = product(sl, ore);
        sl.playSound(null, worldPosition, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.9f, 0.6f + 0.3f * Math.min(1f, turns / (float) Dressing.CRANK_STAMP_MILL.strokes()));
        sl.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.3f, 0.7f);
        motes(sl, new ItemParticleOption(ParticleTypes.ITEM, ore.copyWithCount(1)), 6, 8, 5.5, 8, 0.2, 0.06);
        motes(sl, ParticleTypes.WHITE_ASH, 4, 8, 6, 6, 0.25, 0.01);   // rock dust
        if (turns < Dressing.CRANK_STAMP_MILL.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Dressing.CRANK_STAMP_MILL.progress(done), crushed));
            return true;
        }
        // a stroke in a full swing ({@link Swing}) may finish more than one
        Optional<ServerPlayer> player = who.asPlayer().filter(p -> !(p instanceof FakePlayer));
        while (turns >= Dressing.CRANK_STAMP_MILL.strokes() && hasOre() && roomFor(inventory.input())) {
            if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
                Cue.spent(player.get());   // the last turn waits for a meal
                break;
            }
            turns -= Dressing.CRANK_STAMP_MILL.strokes();
            inventory.consumeInput();
            for (ItemStack made : made(crushed.copy())) intoTray(made);
            Cue.done(sl, worldPosition);
            if (!SpecimenMachines.sample(crushed)) player.ifPresent(p -> ExileXp.award(p, Skill.MINING, XP));
        }
        turns = hasOre() ? Math.min(turns, Dressing.CRANK_STAMP_MILL.strokes() - 1) : 0;
        worked();
        return true;
    }

    /** Takes the tray's first stack, for a worker. */
    @Override
    public ItemStack take(Worker who) {
        return inventory.take();
    }

    @Override public Optional<Skill> skill() { return Optional.of(Skill.MINING); }

    @Override public int strokeTicks() { return 12; }

    private static ItemStack product(ServerLevel level, ItemStack stock) {
        return SpecimenMachines.sample(stock) ? SpecimenMachines.grind(level, stock)
                : OreDressing.broken(level, stock, Dressing.CRANK_STAMP_MILL);
    }

    private static List<ItemStack> made(ItemStack crushed) {
        if (SpecimenMachines.sample(crushed)) return List.of(crushed);
        List<ItemStack> out = new ArrayList<>(List.of(crushed));
        ItemStack gravel = OreDressing.gangue(Dressing.CRANK_STAMP_MILL.byproducts());
        if (!gravel.isEmpty()) out.add(gravel);
        return out;
    }

    /** Whether the tray takes all one more ore gives. */
    private boolean roomFor(ItemStack ore) {
        if (SpecimenMachines.sample(ore) && level instanceof ServerLevel server) {
            ItemStack powder = SpecimenMachines.grind(server, ore);
            return !powder.isEmpty() && inventory.canFit(List.of(powder));
        }
        if (!(level instanceof ServerLevel sl)) return false;
        ItemStack output = OreDressing.broken(sl, ore, Dressing.CRANK_STAMP_MILL);
        return !output.isEmpty() && inventory.canFit(made(output));
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = inventory.storeOutput(stack);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the mill is being broken
        boolean loaded = hasOre();
        if (state.hasProperty(CrankStampMillBlock.LOADED) && state.getValue(CrankStampMillBlock.LOADED) != loaded) {
            level.setBlock(worldPosition, state.setValue(CrankStampMillBlock.LOADED, loaded), 3);
        }
    }

    // --- how it looks ({@link CrankedBlockEntity}) ---

    @Override protected double done() { return Math.min(1, turns / (double) Dressing.CRANK_STAMP_MILL.strokes()); }

    /** A piece of the ore under each stamp, as far as it goes round. */
    @Override
    protected void feed(List<Shown> out) {
        ItemStack ore = inventory.input();
        for (int i = 0; i < Math.min(3, ore.getCount()); i++) {
            out.add(new Shown(ore.copyWithCount(1), 5 + 3 * i, 4.3f, 8, 90, 70 * i, 0, 0.25f));
        }
    }

    @Override protected List<ItemStack> tray() { return inventory.outputs(); }

    @Override protected Vec3 trayFloor() { return new Vec3(8, 1, 1.75); }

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

    /** The sneak-look slip: turns of the crank against the turns an ore takes. */
    @Override
    public List<Tell.Figure> figures() {
        ItemStack ore = inventory.input();
        if (ore.isEmpty()) return List.of();
        return List.of(new Tell.Figure(Tell.Figure.COUNT, ore.copyWithCount(1),
                Component.literal(turns + "/" + Dressing.CRANK_STAMP_MILL.strokes())));
    }

    /** Read at rest, while a player looks. */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack ore = inventory.input();
        if (ore.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Dressing.CRANK_STAMP_MILL.progress(turns), OreDressing.broken(sl, ore, Dressing.CRANK_STAMP_MILL));
    }
}
