package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.multiblock.form.ThermalFlow;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;

import com.cybersicilian.exile_core.anim.WorkBeat;
import static com.cybersicilian.exile_core.smelting.BlastFurnaceBlock.FACING;
import static com.cybersicilian.exile_core.smelting.BlastFurnaceBlock.HEAT;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile_core.cue.Cue;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.pottery.KilnRecipes;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The blast furnace's hearth (docs/progression/vanilla-rework.md, section 2). Ore and coke dropped down the shaft
 * land here and are taken in; a bellows pump banks a few seconds of blast; while the blast runs on burning coke the
 * heat climbs ({@link BlastRules}), and at white heat ore turns to metal, more at once in a taller shaft. An empty
 * hand taps the metal out of the front. Without its shaft it is only a hearth: no blast, and it cools.
 *
 * <p>A worker runs it through the same verbs ({@link Workable.Station}, docs/station-work.md, #692): fuel and ore in
 * from its supply as a chute would charge it, the bellows pumped whenever the blast has room for another pump while
 * there is ore in, and the metal tapped one stack at a time.
 *
 * <p>Upgrades standing against the shaft or hearth count as on any machine (#2405, {@link MachineUpgrades}, Act 1
 * quality): speed shortens each smelt, efficiency burns less fuel under blast, capacity takes a bigger charge, yield
 * sometimes taps an extra metal.
 */
@KeepsState.Exempt("A worksite: breaking the hearth drops its charge, fuel is spent, metal is dropped.")
public class BlastFurnaceBlockEntity extends BlockEntity implements Workable.Station, Tell, MachineUpgradeHost,
        com.cybersicilian.exile_core.pollution.Burner {
    /** Most fuel energy it banks (about sixteen coke). */
    private static final int MAX_FUEL = 16 * 3200;
    private static final double XP_PER_INGOT = 2.0;
    /** Ticks between pumps at the body's own pace ({@link Swing}): the bellows drawn and closed. */
    private static final int TEMPO = 14;

    private final List<ItemStack> charge = new ArrayList<>();
    private final List<ItemStack> metal = new ArrayList<>();
    /** What the banked fuel is, one stack per kind, kept no larger than the fuel left: the smoke follows it (#2640). */
    private final List<ItemStack> fed = new ArrayList<>();
    private int fuel, blast, work, height;
    private double celsius = BlastRules.AMBIENT;
    /** The upgrades on the shaft and hearth, read at each scan. */
    private final UpgradeWatch ups = new UpgradeWatch();
    /** The shaft when last scanned, its upgrades' footprint; null while it isn't formed. */
    @Nullable private Chamber.Box shaft;
    /** Fuel burned under blast, carried as a fraction so an efficiency upgrade can burn part of a unit a tick. */
    private double burnDebt;
    /**
     * The tuyere shut (#2582): a formed bloomery held from its panel, or by its redstone setting. No blast reaches the
     * hearth, the bellows push nothing, and chutes and funnels neither charge nor tap it; hands still do. Set by
     * {@code BloomeryForm}.
     */
    private boolean shut;
    private final IItemHandler handler = new Handler();

    public BlastFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(SmeltingRegistry.BLAST_FURNACE_BE.get(), pos, state);
    }

    public double celsius() { return celsius; }
    public int height() { return height; }
    public IItemHandler handler() { return handler; }

    // --- read by the formed bloomery's panel (#2582, BloomeryPanel) ---------------------------------------------

    List<ItemStack> charge() { return charge; }

    /** The ore charged, read-only: what a formed bloomery draws going down its shaft (#2306, both sides; it is synced). */
    public List<ItemStack> chargeView() { return java.util.Collections.unmodifiableList(charge); }

    List<ItemStack> metal() { return metal; }

    /** Same ordered stacks the tap draws from. Expose the retained stock, never grant an extraction. */
    public List<ItemStack> metalView() { return java.util.Collections.unmodifiableList(metal); }

    private boolean blowingNow, refused;
    boolean blowingNow() { return blowingNow && !shut; }
    boolean refused() { return refused; }
    int workDone() { return work; }
    int duration() { return Math.max(1,upgrades().ticks(BlastRules.SMELT_TICKS)); }

    int fuel() { return fuel; }

    static int maxFuel() { return MAX_FUEL; }

    int blast() { return blast; }

    /** Ore it holds against what the shaft takes. */
    int chargeCount() { return charged(); }

    int chargeRoom() { return upgrades().scaled(BlastRules.capacity(height)); }

    boolean shut() { return shut; }

    /** How far the ore now in the hearth is to its next ingot, 0 to 1. */
    float smeltProgress() { return Math.min(1f, work / (float) Math.max(1, upgrades().ticks(BlastRules.SMELT_TICKS))); }

    /** Authoritative sample including the installed speed upgrades. */
    private float visibleProgress;
    public float visibleProgress() { return visibleProgress; }

    /** Shuts or opens the tuyere; false when it already stood so. */
    boolean shut(boolean closed) {
        if (shut == closed) return false;
        shut = closed;
        if (closed) blast = 0;
        changed();
        return true;
    }

    /** Taps metal stack {@code index} for {@code who}, or empty. */
    ItemStack tap(Worker who, int index) {
        if (index < 0 || index >= metal.size()) return ItemStack.EMPTY;
        return removeMetal(who, index);
    }

    private int charged() {
        int n = 0;
        for (ItemStack s : charge) n += s.getCount();
        return n;
    }

    private boolean formed() { return height >= BlastRules.MIN_HEIGHT; }

    Chamber.Scan scan() {
        Chamber.Scan s = BlastFurnaceBlock.scan(level, worldPosition);
        height = s.formed() ? s.box().sizeY() : 0;
        shaft = s.formed() ? s.box() : null;
        if (level instanceof net.minecraft.server.level.ServerLevel sl) ups.read(sl, this);
        return s;
    }

    /** The shaft's shell, its walls and inside (#2405); none while it isn't formed. */
    @Override
    public java.util.Collection<BlockPos> upgradeFootprint() { return shaft == null ? List.of() : MachineUpgradeHost.shell(shaft); }

    /** A bloomery is an Act 1 machine. */
    @Override
    public int upgradeAct() { return 1; }

    @Override
    public UpgradeSearch.Result readUpgrades(ServerLevel level) {
        var profile = Fittings.family("bloomery");
        return MachineUpgrades.read(level, upgradeFootprint(), upgradeSlots(), upgradeAct(),
                profile::accepts, profile::acceptsLoose);
    }

    /** What the upgrades on the shaft and hearth do to this furnace (none until it is scanned). */
    public UpgradeStats upgrades() { return ups.stats(); }

    // --- taking in what falls down the shaft ------------------------------------------------------------------

    private void takeFalling() {
        if (level == null) return;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(worldPosition.above()))) {
            ItemStack s = e.getItem();
            int took = take(s, false);
            if (took > 0) {
                s.shrink(took);
                if (s.isEmpty()) e.discard();
                else e.setItem(s);
                level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.2f, 1.6f);
            }
        }
    }

    /** Takes as much of the stack as it can (fuel first, then ore); returns how many. */
    int take(ItemStack s, boolean simulate) {
        if (s.isEmpty() || !formed()) return 0;
        if (s.is(SmeltingRegistry.BLAST_FUELS)) {
            int e = FuelTable.energy(s);
            if (e <= 0) return 0;
            int n = Math.min(s.getCount(), Math.max(0, (MAX_FUEL - fuel) / e));
            if (n > 0 && !simulate) {
                fuel += n * e;
                feed(s, n);
                ThermalFlow.in(this,"bloom_fuel",s,n,fuel);
                changed();
            }
            return n;
        }
        if (KilnRecipes.metal(level, s).isEmpty()) return 0;
        int n = Math.min(s.getCount(), upgrades().scaled(BlastRules.capacity(height)) - charged());
        if (n > 0 && !simulate) {
            var before = ThermalFlow.before(charge);
            add(charge, s.copyWithCount(n));
            ThermalFlow.loaded(this,"bloom_load",charge,before,-1);
            changed();
        }
        return Math.max(0, n);
    }

    /** Notes {@code n} of {@code s} fed in, then scales what is noted down to the fuel still banked (the rest burned). */
    private void feed(ItemStack s, int n) {
        add(fed, s.copyWithCount(n));
        double noted = 0;
        for (ItemStack f : fed) noted += (double) FuelTable.energy(f) * f.getCount();
        if (noted <= fuel || noted <= 0) return;
        double k = fuel / noted;
        for (ItemStack f : fed) f.setCount(Math.max(1, (int) Math.round(f.getCount() * k)));
    }

    /** While it holds fuel, it smokes by the fuel fed in ({@code exile/pollution/air_mixes.json} inputs, #2640). */
    @Override
    public List<ItemStack> burning() { return fuel > 0 ? List.copyOf(fed) : List.of(); }

    /** Banks fuel energy directly, for the GameTest where no coke item is loaded. */
    void stoke(int energy) {
        fuel = Math.min(MAX_FUEL, fuel + energy);
    }

    // --- the bellows and the tap ------------------------------------------------------------------------------

    public void pump(ServerPlayer player) { pump(Worker.of(player)); }

    /** One pump of the bellows; false when there is no shaft to blow through. */
    public boolean pump(Worker who) {
        if (shut) {   // the tuyere is shut from the panel (#2582)
            who.cue(p -> Cue.no(p, worldPosition, Why.BUSY));
            return false;
        }
        Chamber.Scan s = scan();
        if (!s.formed()) {
            who.cue(p -> Cue.no(p, worldPosition, Why.MISSING));
            return false;
        }
        int strokes = Swing.stroke(who, worldPosition, TEMPO, Skill.SMITHING, WorkBeat.PUMP, "smithy");
        for (int n = strokes; n > 0; n--) blast = BlastRules.pump(blast);
        if (strokes > 0) {
            ThermalFlow.action(this,"bloom_pump",TEMPO,strokes,blast);
            changed();
        }
        if (level instanceof ServerLevel sl) {
            Direction f = getBlockState().getValue(FACING);
            sl.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4f, 0.6f);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, worldPosition.getX() + 0.5,
                    worldPosition.getY() + height + 1.2, worldPosition.getZ() + 0.5, 6, 0.15, 0.1, 0.15, 0.02);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, worldPosition.getX() + 0.5 + f.getStepX() * 0.6,
                    worldPosition.getY() + 0.3, worldPosition.getZ() + 0.5 + f.getStepZ() * 0.6, 3, 0.1, 0.1, 0.1, 0.01);
        }
        status(who);
        return true;
    }

    /** An empty hand: tap all the metal out of the front, else read the hearth. */
    public void handUse(ServerPlayer player) {
        Worker who = Worker.of(player);
        if (!metal.isEmpty()) {
            while (!metal.isEmpty()) who.receive(tap(who));
            return;
        }
        if (level != null && !charge.isEmpty() && KilnRecipes.metal(level,charge.get(0)).isEmpty()) {
            ItemStack returned = charge.remove(0);
            work = 0;
            refused = false;
            ThermalFlow.out(this,"bloom_return",returned,0,-1);
            who.receive(returned);
            changed();
            return;
        }
        Chamber.Scan s = scan();
        if (!s.formed()) {
            Cue.no(player, worldPosition, Why.MISSING);
            return;
        }
        status(who);
    }

    /** Taps one stack of metal; a player tapping it learns Smithing by it. */
    private ItemStack tap(Worker who) {
        if (metal.isEmpty()) return ItemStack.EMPTY;
        return removeMetal(who,0);
    }

    private ItemStack removeMetal(Worker who, int index) {
        ItemStack s = metal.remove(index);
        ThermalFlow.out(this,"bloom_out",s,index,-1);
        who.asPlayer().ifPresent(p -> ExileXp.award(p, Skill.SMITHING, s.getCount() * XP_PER_INGOT));
        if (level != null) level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.2f);
        changed();
        return s;
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        return Tell.Dial.of(Cue.Gauge.HEAT, (celsius - BlastRules.AMBIENT) / (BlastRules.PEAK - BlastRules.AMBIENT), charge);
    }

    /** The sneak-look slip (docs/diegetic-tells.md, layer 4): heat in degrees, fuel, charge and metal waiting. */
    @Override
    public List<Tell.Figure> figures() {
        int ore = 0, ingots = 0;
        for (ItemStack s : charge) ore += s.getCount();
        for (ItemStack s : metal) ingots += s.getCount();
        return List.of(
                Tell.Figure.of(Tell.Figure.HEAT, net.minecraft.world.item.Items.BLAZE_POWDER, String.format("%,d \u00b0C", Math.round(celsius))),
                Tell.Figure.of(Tell.Figure.FUEL, net.minecraft.world.item.Items.CHARCOAL, String.valueOf(fuel)),
                Tell.Figure.of(Tell.Figure.COUNT, net.minecraft.world.item.Items.RAW_IRON, String.valueOf(ore)),
                Tell.Figure.of(Tell.Figure.COUNT, net.minecraft.world.item.Items.IRON_INGOT, String.valueOf(ingots)));
    }

    private void status(Worker who) {
        double heat = (celsius - BlastRules.AMBIENT) / (BlastRules.PEAK - BlastRules.AMBIENT);
        ItemStack[] shown = charge.toArray(ItemStack[]::new);
        who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.HEAT, heat, shown));
    }

    // --- the hearth's verbs for workers (Workable.Station) -----------------------------------------------------

    @Override
    public Step next() {
        if (!scan().formed()) return new Step.Blocked(List.of(worldPosition.above()));
        if (!metal.isEmpty()) return new Step.Take(metal.get(0).copy());
        ItemStack[] fuels = Cue.of(SmeltingRegistry.BLAST_FUELS);   // the room left, a haul each (#2818)
        Step.Load fuelStep = Step.Load.batchOf("fuel", s -> s.is(SmeltingRegistry.BLAST_FUELS) && take(s, true) > 0,
                (MAX_FUEL - fuel) / Math.max(1, FuelTable.energyOfFirst(fuels)), fuels);
        if (fuel == 0) return fuelStep;
        Step.Load oreStep = Step.Load.batchOf("ore", s -> take(s, true) > 0 && !s.is(SmeltingRegistry.BLAST_FUELS),
                chargeRoom() - charged(), new ItemStack(net.minecraft.world.item.Items.RAW_IRON));
        Step work = blast <= BlastRules.MAX_BLAST - BlastRules.PUMP_TICKS
                ? new Step.Stroke(s -> s.is(AlchemyRegistry.BELLOWS.get()), List.of(new ItemStack(AlchemyRegistry.BELLOWS.get())))
                : new Step.Wait(blast);
        Step rest = charge.isEmpty() ? oreStep : oreStep.orElse(work);
        return fuel < MAX_FUEL / 4 ? fuelStep.orElse(rest) : rest;
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        if (height == 0) scan();
        int took = take(held, false);
        if (took > 0 && who.spends()) held.shrink(took);
        return took > 0;
    }

    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        return tool.is(AlchemyRegistry.BELLOWS.get()) && pump(who);
    }

    @Override
    public ItemStack take(Worker who) {
        return tap(who);
    }

    @Override
    public Optional<Skill> skill() {
        return Optional.of(Skill.SMITHING);
    }

    // --- the fire ---------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlastFurnaceBlockEntity be) {
        long t = level.getGameTime();
        if (t % 40 == 0) be.scan();
        if (be.shut) be.blast = 0;
        else if (t % 10 == 0) be.takeFalling();
        boolean blowing = be.blast > 0 && be.fuel > 0 && be.formed();
        if (be.blast > 0) be.blast--;
        if (blowing) {
            be.burnDebt += BlastRules.BURN_PER_TICK * be.upgrades().fuel();
            int burn = (int) be.burnDebt;
            be.burnDebt -= burn;
            be.fuel = Math.max(0, be.fuel - burn);
        }
        else if (be.fuel > 0 && be.celsius > BlastRules.AMBIENT && t % 4 == 0) be.fuel--;
        if (be.fuel == 0) be.fed.clear();
        be.blowingNow = blowing;
        be.celsius = BlastRules.step(be.celsius, blowing, be.fuel > 0);
        if (be.charge.isEmpty()) be.refused = false;
        if (!be.shut && be.formed() && BlastRules.smelting(be.celsius) && !be.charge.isEmpty()) {
            be.work += BlastRules.parallel(be.height);
            int smelt = be.duration();
            if (be.work >= smelt) {
                int made = 0;
                var paid=new ProcessWork.Operation();
                while (be.work >= smelt && !be.charge.isEmpty()) {
                    // A data reload can retire a recipe while the ore is already inside.
                    int n = be.smeltOne(paid);
                    if (n == 0) {
                        be.refused = true;
                        be.work = Math.max(0, smelt - BlastRules.parallel(be.height));
                        break;
                    }
                    be.refused = false;
                    made += n;
                    be.work -= smelt;
                }
                int interval=Math.ceilDiv(smelt, Math.max(1,BlastRules.parallel(be.height)));
                if (!paid.input().empty()) {
                    paid.retained(be,Math.min(interval,32),ProcessWork.Destination.CHUTE);
                    ThermalFlow.finished(be,made);
                    be.changed();
                }
            } else if (t%10==0) {
                level.sendBlockUpdated(pos,state,state,Block.UPDATE_CLIENTS);
            }
        } else if (be.charge.isEmpty()) {
            be.work = 0;
        }
        int stage = BlastRules.stage(be.celsius);
        if (stage != state.getValue(HEAT)) level.setBlock(pos, state.setValue(HEAT, stage), Block.UPDATE_ALL);
        if (t % 100 == 0) be.setChanged();
    }

    private int smeltOne(ProcessWork.Operation paid) {
        ItemStack ore = charge.get(0);
        ItemStack out = KilnRecipes.metal(level, ore);
        if (out.isEmpty()) return 0;
        paid.input().add(ore,1);
        ore.shrink(1);
        if (ore.isEmpty()) charge.remove(0);
        if (upgrades().yield() > 0 && level.random.nextDouble() < upgrades().yield()) out.grow(1);
        paid.output().add(out);
        int produced = out.getCount();
        add(metal, out);
        return produced;
    }

    void dropAll() {
        if (level == null) return;
        for (ItemStack s : charge) Block.popResource(level, worldPosition, s.copy());
        for (ItemStack s : metal) Block.popResource(level, worldPosition, s.copy());
        charge.clear();
        metal.clear();
    }

    private static void add(List<ItemStack> into, ItemStack s) {
        for (ItemStack have : into) {
            if (ItemStack.isSameItemSameComponents(have, s) && have.getCount() < have.getMaxStackSize()) {
                int move = Math.min(s.getCount(), have.getMaxStackSize() - have.getCount());
                have.grow(move);
                s.shrink(move);
                if (s.isEmpty()) return;
            }
        }
        if (!s.isEmpty()) into.add(s);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // --- automation: chutes charge it, funnels take the metal -------------------------------------------------

    private final class Handler implements IItemHandler {
        @Override public int getSlots() { return 1 + metal.size(); }

        @Override public ItemStack getStackInSlot(int slot) {
            return slot == 0 || slot > metal.size() ? ItemStack.EMPTY : metal.get(slot - 1);
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || shut) return stack;
            if (height == 0) scan();
            int took = take(stack, simulate);
            return took <= 0 ? stack : stack.copyWithCount(stack.getCount() - took);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot == 0 || shut || slot > metal.size() || amount <= 0) return ItemStack.EMPTY;
            ItemStack s = metal.get(slot - 1);
            ItemStack out = s.copyWithCount(Math.min(amount, s.getCount()));
            if (!simulate) {
                s.shrink(out.getCount());
                if (s.isEmpty()) metal.remove(slot - 1);
                ThermalFlow.out(BlastFurnaceBlockEntity.this,"bloom_out",out,slot-1,-1);
                changed();
            }
            return out;
        }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0; }
    }

    // --- saving -----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("charge", save(charge, registries));
        tag.put("metal", save(metal, registries));
        tag.put("fed", save(fed, registries));
        tag.putInt("fuel", fuel);
        tag.putInt("blast", blast);
        tag.putDouble("blast_fraction",burnDebt);
        tag.putInt("work", work);
        tag.putInt("height", height);
        tag.putBoolean("shut", shut);
        tag.putDouble("celsius", celsius);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        load(tag.getList("charge", Tag.TAG_COMPOUND), charge, registries);
        load(tag.getList("metal", Tag.TAG_COMPOUND), metal, registries);
        load(tag.getList("fed", Tag.TAG_COMPOUND), fed, registries);
        fuel = tag.getInt("fuel");
        blast = tag.getInt("blast");
        double debt = tag.getDouble("blast_fraction");
        burnDebt = debt >= 0 && debt < 1 ? debt : 0;
        work = tag.getInt("work");
        visibleProgress = Math.clamp(tag.getFloat("show_work"),0f,1f);
        height = tag.getInt("height");
        shut = tag.getBoolean("shut");
        celsius = tag.contains("celsius") ? tag.getDouble("celsius") : BlastRules.AMBIENT;
    }

    private static ListTag save(List<ItemStack> list, HolderLookup.Provider registries) {
        ListTag out = new ListTag();
        for (ItemStack s : list) if (!s.isEmpty()) out.add(s.save(registries));
        return out;
    }

    private static void load(ListTag in, List<ItemStack> into, HolderLookup.Provider registries) {
        into.clear();
        for (int i = 0; i < in.size(); i++) ItemStack.parse(registries, in.getCompound(i)).ifPresent(into::add);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putFloat("show_work",charge.isEmpty()?0:smeltProgress());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
