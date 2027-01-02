package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.multiblock.form.ThermalFlow;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import static com.cybersicilian.exile_core.pottery.KilnHatchBlock.FACING;
import static com.cybersicilian.exile_core.pottery.KilnHatchBlock.LIT;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile.rules.pottery.KilnRules;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A built kiln (docs/progression/vanilla-rework.md, section 1): the hatch in the wall of a closed chamber of kiln
 * walls. The chamber is any hollow box up to {@link KilnRules#MAX_INNER} a side; a bigger one holds more pieces and
 * fires each for less fuel ({@link KilnRules}). Loading is the pit kiln's: pieces, then fuel energy to the firing's
 * need with at least one kindling, then an igniter. The walls keep rain off; a wall broken mid-firing lets the heat
 * out and the fire dies (the fuel is spent, the pieces wait). An empty hand takes fired pieces out. Upgrades standing
 * against the walls count as on any machine (#2405, {@link MachineUpgrades}, Act 1 quality): speed shortens the firing,
 * efficiency cuts the fuel it needs, capacity holds more pieces, yield sometimes fires an extra piece.
 */
@KeepsState.Exempt("A worksite: breaking the hatch drops the pieces and, unlit, the fuel.")
public class KilnHatchBlockEntity extends BlockEntity implements Workable.Station, Tell, MachineUpgradeHost,
        com.cybersicilian.exile_core.pollution.Burner {
    private final List<ItemStack> pieces = new ArrayList<>();
    private final List<ItemStack> fuel = new ArrayList<>();
    private int energy, kindling, burnLeft, burnTotal;
    private boolean fired;
    /**
     * The damper shut (#2582): a formed kiln held from its panel, or by its redstone setting. A lit firing stops counting
     * down and funnels neither load nor unload it; hands still do. Set by {@code KilnForm}.
     */
    private boolean damped;
    /** The chamber when last scanned (synced so the renderer can lay pieces on its floor). */
    @Nullable private Chamber.Box box;
    /** The upgrades on the walls, read at each scan. */
    private final UpgradeWatch ups = new UpgradeWatch();
    private final IItemHandler handler = new Handler();

    public KilnHatchBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.KILN_HATCH_BE.get(), pos, state);
    }

    public List<ItemStack> pieces() { return pieces; }
    @Nullable public Chamber.Box box() { return box; }
    public boolean lit() { return getBlockState().getValue(LIT); }
    public boolean fired() { return fired; }
    public IItemHandler handler() { return handler; }
    int energy() { return energy; }
    int kindling() { return kindling; }
    public float progress() { return burnTotal <= 0 ? 0f : 1f - (float) burnLeft / burnTotal; }

    // --- read by the formed kiln's panel (#2582, KilnPanel) -----------------------------------------------------

    /** The fuel packed in, one stack per kind. */
    public List<ItemStack> fuel() { return fuel; }

    /** While lit, it smokes by the fuel packed in (#2640, {@code exile/pollution/air_mixes.json} inputs). */
    @Override
    public List<ItemStack> burning() { return lit() ? List.copyOf(fuel) : List.of(); }

    // Transient. Removal, a blocked stack or a sleeping master immediately restores local emissions.
    private com.cybersicilian.exile_core.multiblock.form.Fittings.Site chimney;
    private long chimneyUntil;

    void route(com.cybersicilian.exile_core.multiblock.form.Fittings.Site at) {
        chimney = at;
        chimneyUntil = level == null ? 0 : level.getGameTime() + KilnForm.CHECK_TICKS;
    }

    @Override
    public BlockPos exhaust(BlockPos source) {
        if (level == null || chimney == null || level.getGameTime() > chimneyUntil
                || !level.isLoaded(chimney.at()) || !level.isLoaded(chimney.at().above())
                || !chimney.mount().matches(level.getBlockState(chimney.at()))
                || !level.isEmptyBlock(chimney.at().above())) return source;
        return chimney.at().above();
    }

    /** Pieces in against the chamber's room. */
    public int pieceCount() { return count(); }

    public int room() { return capacity(); }

    /** Ticks of firing left (0 unlit). */
    public int burnLeft() { return burnLeft; }
    int burnTotal() { return burnTotal; }

    public boolean damped() { return damped; }

    /** Shuts or opens the damper; false when it already stood so. */
    public boolean damp(boolean shut) {
        if (damped == shut) return false;
        damped = shut;
        changed();
        return true;
    }

    /** Fired stack {@code index} out, or empty (unfired, or no such stack). */
    public ItemStack takeFired(int index) {
        if (!fired || index < 0 || index >= pieces.size()) return ItemStack.EMPTY;
        var seats = ThermalFlow.shelves(pieces,volume());
        ItemStack s = pieces.remove(index);
        ThermalFlow.out(this,"kiln_out",s,index,seats.difference(pieces));
        if (pieces.isEmpty()) fired = false;
        changed();
        return s;
    }

    private int count() {
        int n = 0;
        for (ItemStack s : pieces) n += s.getCount();
        return n;
    }

    // --- the chamber ------------------------------------------------------------------------------------------

    /** Scans the chamber behind the hatch and keeps the box (or none) for the renderer and capacity. */
    Chamber.Scan scan() {
        Chamber.Scan s = level == null ? null : KilnHatchBlock.scan(level, worldPosition, getBlockState().getValue(FACING));
        Chamber.Box was = box;
        box = s != null && s.formed() ? s.box() : null;
        if (!java.util.Objects.equals(was, box)) changed();
        if (level instanceof net.minecraft.server.level.ServerLevel sl) ups.read(sl, this);
        return s;
    }

    /** The chamber's shell, its walls and inside (#2405); none while it isn't formed. */
    @Override
    public java.util.Collection<BlockPos> upgradeFootprint() { return box == null ? List.of() : MachineUpgradeHost.shell(box); }

    /** A built kiln is an Act 1 machine. */
    @Override
    public int upgradeAct() { return 1; }

    @Override
    public UpgradeSearch.Result readUpgrades(net.minecraft.server.level.ServerLevel level) {
        var profile = Fittings.family("kiln");
        return MachineUpgrades.read(level, upgradeFootprint(), upgradeSlots(), upgradeAct(),
                profile::accepts, profile::acceptsLoose);
    }

    /** What the upgrades on the walls do to this kiln (none until the chamber is scanned). */
    public UpgradeStats upgrades() { return ups.stats(); }

    /** How many pieces the chamber holds, with its capacity upgrades. */
    private int capacity() { return upgrades().scaled(KilnRules.capacity(volume())); }

    private int volume() { return box == null ? 0 : box.volume(); }

    /**
     * Refractory lining (#3274): a kiln whose walls are at least half {@link PotteryRegistry#REFRACTORY_WALLS}
     * (seared/fireproof bricks or termite mounds) holds heat better and needs 25% less fuel per firing.
     */
    private double liningFactor() {
        if (level == null || box == null) return 1.0;
        int walls = 0, refractory = 0;
        for (BlockPos p : MachineUpgradeHost.shell(box)) {
            if (p.equals(worldPosition)) continue;
            BlockState s = level.getBlockState(p);
            if (!s.is(PotteryRegistry.KILN_WALLS)) continue;
            walls++;
            if (s.is(PotteryRegistry.REFRACTORY_WALLS)) refractory++;
        }
        return walls > 0 && refractory * 2 >= walls ? 0.75 : 1.0;
    }

    /** The fuel this firing needs: the hungriest piece's pit need, scaled by the chamber, upgrades and lining. */
    int need() {
        int base = 0;
        for (ItemStack s : pieces) {
            PotteryTables.Firing f = KilnRecipes.firing(level, s, true);
            if (f != null) base = Math.max(base, f.energy() > 0 ? f.energy() : FuelTable.kilnDefaultEnergy());
        }
        int need = KilnRules.need(base > 0 ? base : FuelTable.kilnDefaultEnergy(), Math.max(1, volume()));
        return Math.max(1, (int) Math.ceil(need * upgrades().fuel() * liningFactor()));
    }

    // --- loading: the player's clicks and a worker's actions both come here (docs/station-work.md) --------------

    public boolean addPiece(ServerPlayer player, ItemStack stack) { return addPiece(Worker.of(player), stack); }

    public boolean addPiece(Worker who, ItemStack stack) {
        if (lit() || fired || energy > 0 || kindling > 0) {
            return say(who, fired ? "exile_core.kiln.take_first" : "exile_core.kiln.already_fuelled");
        }
        Chamber.Scan s = scan();
        if (s == null || !s.formed()) return say(who, problem(s));
        if (KilnRecipes.firing(level, stack, true) == null) {
            return say(who, KilnRecipes.refusal(level, stack, true));
        }
        int room = capacity() - count();
        if (room <= 0) return say(who, "exile_core.kiln.full");
        int n = Math.min(room, stack.getCount()); // one use sets the whole held stack in (fewer clicks)
        var before = ThermalFlow.shelves(pieces, volume());
        merge(pieces, stack.copyWithCount(n));
        before.entered(this, pieces);
        if (who.spends()) stack.shrink(n);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.7f, 1f);
        changed();
        double fill = count() / (double) capacity();
        ItemStack[] shown = pieces.toArray(ItemStack[]::new);
        who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.FILL, fill, shown));
        return true;
    }

    public boolean addFuel(ServerPlayer player, ItemStack stack) { return addFuel(Worker.of(player), stack); }

    /** Packs as much of {@code stack} as the firing still takes; true if any went in. */
    public boolean addFuel(Worker who, ItemStack stack) {
        if (lit() || fired) return false;
        if (pieces.isEmpty()) {
            say(who, "exile_core.pottery.kiln.no_pieces");
            return false;
        }
        // The walls' upgrades as they stand now: one set since the pieces went in changes the fuel the firing takes,
        // and lighting reads them afresh, so packing to a stale need left the kiln short (#2917).
        if (level instanceof net.minecraft.server.level.ServerLevel sl) ups.read(sl, this);
        int need = need(), min = FuelTable.kilnMinKindling();
        var fuelItem = stack.copyWithCount(1);
        int took = 0;
        // One use packs as much of the held stack as the firing still takes (a big kiln wants a lot of fuel).
        while (!stack.isEmpty()) {
            if (!takesFuel(stack, need, min)) break;
            boolean isKindling = FuelTable.kindling(stack);
            energy = FireRules.add(energy, FuelTable.energy(stack), need);
            if (isKindling) kindling++;
            boolean bucket = stack.hasCraftingRemainingItem();
            if (!bucket) merge(fuel, stack.copyWithCount(1));
            FuelTable.consume(who, stack);
            took++;
            if (bucket || !who.spends() && took >= 64) break;
        }
        if (took == 0) {
            say(who, FireRules.kilnReady(energy, need, kindling, min) ? "exile_core.pottery.kiln.packed"
                    : FuelTable.energy(stack) <= 0 && !FuelTable.kindling(stack) ? "exile_core.pottery.kiln.wont_burn"
                    : "exile_core.pottery.kiln.needs_kindling");
            return false;
        }
        ThermalFlow.in(this,"kiln_fuel",fuelItem,took,energy);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7f, 1f);
        changed();
        status(who);
        return true;
    }

    private boolean takesFuel(ItemStack stack, int need, int min) {
        return FuelTable.burnable(stack)
                && (FireRules.accepts(energy, FuelTable.energy(stack), need) || FuelTable.kindling(stack) && kindling < min);
    }

    public boolean light(ServerPlayer player) { return light(Worker.of(player)); }

    public boolean light(Worker who) {
        Chamber.Scan s = scan();
        if (s == null || !s.formed()) return say(who, problem(s));
        if (!FireRules.kilnReady(energy, need(), kindling, FuelTable.kilnMinKindling())) {
            status(who);
            return false;
        }
        burnTotal = SkillGains.faster(firingTicks(pieces),
                ExileSkills.bonus(who.asPlayer().orElse(null), "pottery.kiln_speed"));
        if (!ClaySeams.light(level, worldPosition, pieces, who)) return false;
        burnLeft = burnTotal;
        com.cybersicilian.exile_core.food.campfire.Flues.firing(level, worldPosition, who.asPlayer().orElse(null));
        setLit(true);
        ThermalFlow.action(this,"kiln_light",16,count(),burnTotal);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
        say(who, "exile_core.pottery.kiln.lit");
        return true;
    }

    /**
     * The ticks this kiln fires {@code load} for: its slowest piece's pit time, scaled by the kiln and its upgrades. The
     * one firing time, read by lighting and by the kiln yard's board (#2673), so a yard load fires as long as by hand.
     */
    int firingTicks(List<ItemStack> load) {
        int ticks = 0;
        for (ItemStack p : load) {
            PotteryTables.Firing f = KilnRecipes.firing(level, p, true);
            if (f != null) ticks = Math.max(ticks, f.ticks());
        }
        return upgrades().ticks(KilnRules.ticks(ticks > 0 ? ticks : PitKilnBlockEntity.DEFAULT_TICKS));
    }

    /** Lights it with {@code igniter}, which is worn or spent if it caught (a torch is neither). */
    public boolean ignite(Worker who, ItemStack igniter) {
        if (lit() || !light(who)) return false;
        Beats.beat(who, WorkBeat.LIGHT, "kiln");   // the body's beat (#2884)
        if (!igniter.is(Items.TORCH)) who.use(igniter);
        return true;
    }

    /** One stack of fired pieces out, or empty. */
    public ItemStack takeFired() {
        return takeFired(pieces.size() - 1);
    }

    public void handUse(ServerPlayer player) { handUse(Worker.of(player)); }

    /** An empty hand: fired pieces out (sneak: all of them), else the status or what is wrong with the chamber. */
    public void handUse(Worker who) {
        if (fired && !pieces.isEmpty()) {
            int stacks = who.bulk() ? pieces.size() : 1;
            for (int i = 0; i < stacks; i++) who.receive(takeFired());
            who.asPlayer().ifPresent(p -> com.cybersicilian.exile_core.event.NicheActs.credit(p,
                    com.cybersicilian.exile_core.event.NicheActs.FIRE_CLAY, null, stacks));
            return;
        }
        if (lit()) {
            float done = progress();
            ItemStack[] shown = pieces.toArray(ItemStack[]::new);
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, done, shown));
            return;
        }
        Chamber.Scan s = scan();
        if (s == null || !s.formed()) {
            say(who, problem(s));
            if (s != null && level instanceof net.minecraft.server.level.ServerLevel sl) {
                who.cue(p -> sl.sendParticles(p, net.minecraft.core.particles.ParticleTypes.SMOKE, true,
                        s.x() + 0.5, s.y() + 0.5, s.z() + 0.5, 8, 0.2, 0.2, 0.2, 0.01));
            }
            return;
        }
        if (pieces.isEmpty()) who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.FILL, 0));
        else status(who);
    }

    // --- the station's verbs for workers (Workable.Station) ----------------------------------------------------

    @Override
    public Step next() {
        if (fired && !pieces.isEmpty()) return new Step.Take(pieces.get(pieces.size() - 1).copy());
        if (lit()) return new Step.Wait(burnLeft);
        Chamber.Scan s = scan();
        if (s == null || !s.formed()) {
            return new Step.Blocked(s == null ? List.of() : List.of(new BlockPos(s.x(), s.y(), s.z())));
        }
        int need = need(), min = FuelTable.kilnMinKindling();
        ItemStack[] fuels = kindling < min && energy >= need ? Cue.of(PotteryRegistry.KINDLING) : new ItemStack[] {new ItemStack(Items.CHARCOAL)};
        Step fuelOrLight = FireRules.kilnReady(energy, need, kindling, min)
                ? new Step.Stroke(st -> st.is(PotteryRegistry.IGNITERS), List.of(Cue.of(PotteryRegistry.IGNITERS)))
                : Step.Load.batchOf("fuel", st -> takesFuel(st, need, min),   // the whole fuel load a haul (#2818)
                        FireRules.kilnLoad(energy, need, kindling, min, FuelTable.energyOfFirst(fuels)), fuels);
        boolean loading = energy == 0 && kindling == 0 && count() < capacity();
        if (!loading) return fuelOrLight;
        Step.Load pieceStep = Step.Load.batchOf("piece", st -> KilnRecipes.firing(level, st, true) != null,   // a kiln-load a haul (#2813)
                capacity() - count(), Cue.of(PotteryRegistry.FIRABLE));
        return pieces.isEmpty() ? pieceStep : pieceStep.orElse(fuelOrLight);
    }

    /** Pieces while it is still being loaded, else fuel: the same choice the hatch makes for a held item. */
    @Override
    public boolean offer(Worker who, ItemStack held) {
        boolean piece = energy == 0 && kindling == 0 && KilnRecipes.firing(level, held, true) != null;
        if (!piece && FuelTable.burnable(held) && !pieces.isEmpty() && !fired) return addFuel(who, held);
        return addPiece(who, held); // a piece, or a refusal the hatch shows
    }

    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        return tool.is(PotteryRegistry.IGNITERS) && ignite(who, tool);
    }

    @Override
    public ItemStack take(Worker who) {
        return takeFired();
    }

    private void status(Worker who) {
        int need = need(), min = FuelTable.kilnMinKindling();
        if (kindling < min) who.cue(p -> Cue.want(p, worldPosition, Cue.of(PotteryRegistry.KINDLING)));
        else {
            double share = energy / (double) Math.max(1, need);
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.FUEL, share));
        }
    }

    private static String problem(@Nullable Chamber.Scan s) {
        if (s == null || s.problem() == null) return "exile_core.kiln.problem.no_inside";
        return "exile_core.kiln.problem." + s.problem().name().toLowerCase(java.util.Locale.ROOT);
    }

    private boolean say(Worker who, String key) {
        if (key.equals("exile_core.pottery.kiln.lit")) {
            ItemStack[] shown = pieces.toArray(ItemStack[]::new);
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, 0, shown));
        } else if (key.equals("exile_core.pottery.kiln.needs_kindling")) {
            who.cue(p -> Cue.want(p, worldPosition, Cue.of(PotteryRegistry.KINDLING)));
        } else {
            who.cue(p -> Cue.no(p, worldPosition, Why.MISSING));
        }
        return false;
    }

    // --- burning ----------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, KilnHatchBlockEntity kiln) {
        if (!state.getValue(LIT) || kiln.damped) return;   // damped: the firing waits where it is (#2582)
        if (level.getGameTime() % 100 == 0) {
            Chamber.Scan s = kiln.scan();
            if (s == null || !s.formed()) {
                kiln.goOut();
                return;
            }
        }
        if (--kiln.burnLeft <= 0) kiln.fire();
        else if (level.getGameTime() % 200 == 0) kiln.setChanged();
    }

    /** The heat got out: the fuel is spent and the pieces stay unfired. */
    private void goOut() {
        ThermalFlow.action(this,"kiln_quench",18,count(),Math.max(0,burnLeft));
        clearFuel();
        burnLeft = 0;
        if (level != null) level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 1f);
        setLit(false);
    }

    /** Ends the firing now (the tick does it when the burn runs out; package-private for the GameTest). */
    void fire() {
        var firing=new ProcessWork.Operation();
        int made = 0;
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : pieces) {
            PotteryTables.Firing f = KilnRecipes.firing(level, s, true);
            ItemStack product = f == null ? ItemStack.EMPTY :
                    new ItemStack(BuiltInRegistries.ITEM.get(f.result()), f.count() * s.getCount() + extra(s.getCount()));
            if (product.isEmpty()) {
                // A route removed while firing leaves its raw stock available for collection.
                out.add(s);
                continue;
            }
            firing.input().add(s);
            firing.output().add(product);
            made += product.getCount();
            merge(out, product);
        }
        pieces.clear();
        for (ItemStack s : out) splitInto(pieces, s);
        clearFuel();
        burnLeft = 0;
        fired = true;
        if (made > 0) {
            firing.retained(this,32,ProcessWork.Destination.CHUTE);
            ThermalFlow.finished(this,made);
            ThermalFlow.action(this,"kiln_fire",32,made,burnTotal);
        }
        if (level != null) level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.8f);
        setLit(false);
    }

    /** Extra pieces a yield upgrade fires out of {@code fired}: each has the yield's chance of a twin. */
    private int extra(int fired) {
        double y = upgrades().yield();
        if (y <= 0 || level == null) return 0;
        int n = 0;
        for (int i = 0; i < fired; i++) if (level.random.nextDouble() < y) n++;
        return n;
    }

    private void clearFuel() {
        fuel.clear();
        energy = 0;
        kindling = 0;
    }

    private void setLit(boolean lit) {
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(LIT, lit), Block.UPDATE_ALL);
        changed();
    }

    void dropAll() {
        if (level == null) return;
        for (ItemStack s : pieces) Block.popResource(level, worldPosition, s.copy());
        if (!lit()) for (ItemStack s : fuel) Block.popResource(level, worldPosition, s.copy());
        pieces.clear();
        clearFuel();
    }

    /** Adds into the first stack of the same item with room, else as a new stack. */
    private static void merge(List<ItemStack> into, ItemStack add) {
        for (ItemStack s : into) {
            if (ItemStack.isSameItemSameComponents(s, add) && s.getCount() < s.getMaxStackSize()) {
                int move = Math.min(add.getCount(), s.getMaxStackSize() - s.getCount());
                s.grow(move);
                add.shrink(move);
                if (add.isEmpty()) return;
            }
        }
        if (!add.isEmpty()) splitInto(into, add);
    }

    private static void splitInto(List<ItemStack> into, ItemStack s) {
        while (s.getCount() > s.getMaxStackSize()) into.add(s.split(s.getMaxStackSize()));
        if (!s.isEmpty()) into.add(s);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The renderer draws across the chamber, so the culling box is the chamber's. */
    public AABB renderBox() {
        if (box == null) return new AABB(worldPosition);
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1).minmax(new AABB(worldPosition));
    }

    // --- automation: funnels load pieces and fuel and take fired pieces -------------------------------------

    private final class Handler implements IItemHandler {
        @Override public int getSlots() { return 1 + pieces.size(); }

        @Override public ItemStack getStackInSlot(int slot) {
            return slot == 0 || slot > pieces.size() ? ItemStack.EMPTY : pieces.get(slot - 1);
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty() || lit() || fired || damped || level == null) return stack;
            if (FuelTable.burnable(stack) && !pieces.isEmpty()) {
                int e = FuelTable.energy(stack), need = need();
                boolean takes = FireRules.accepts(energy, e, need) || (FuelTable.kindling(stack) && kindling < FuelTable.kilnMinKindling());
                if (!takes || stack.hasCraftingRemainingItem()) return stack;
                if (!simulate) {
                    energy = FireRules.add(energy, e, need);
                    if (FuelTable.kindling(stack)) kindling++;
                    merge(fuel, stack.copyWithCount(1));
                    ThermalFlow.in(KilnHatchBlockEntity.this,"kiln_fuel",stack,1,energy);
                    changed();
                }
                return stack.copyWithCount(stack.getCount() - 1);
            }
            if (energy > 0 || kindling > 0 || KilnRecipes.firing(level, stack, true) == null) return stack;
            if (box == null) scan();
            int room = capacity() - count();
            int n = Math.min(room, stack.getCount());
            if (n <= 0) return stack;
            if (!simulate) {
                var before = ThermalFlow.shelves(pieces, volume());
                merge(pieces, stack.copyWithCount(n));
                before.entered(KilnHatchBlockEntity.this, pieces);
                changed();
            }
            return stack.copyWithCount(stack.getCount() - n);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!fired || damped || slot == 0 || slot > pieces.size() || amount <= 0) return ItemStack.EMPTY;
            ItemStack s = pieces.get(slot - 1);
            ItemStack out = s.copyWithCount(Math.min(amount, s.getCount()));
            if (!simulate) {
                var seats = ThermalFlow.shelves(pieces,volume());
                s.shrink(out.getCount());
                if (s.isEmpty()) pieces.remove(slot - 1);
                ThermalFlow.out(KilnHatchBlockEntity.this,"kiln_out",out,slot-1,seats.difference(pieces));
                if (pieces.isEmpty()) fired = false;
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
        tag.put("pieces", saveList(pieces, registries));
        tag.put("fuel", saveList(fuel, registries));
        tag.putInt("energy", energy);
        tag.putInt("kindling", kindling);
        tag.putInt("burn_left", burnLeft);
        tag.putInt("burn_total", burnTotal);
        tag.putBoolean("fired", fired);
        tag.putBoolean("damped", damped);
        if (box != null) {
            tag.putIntArray("box", new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loadList(tag.getList("pieces", Tag.TAG_COMPOUND), pieces, registries);
        loadList(tag.getList("fuel", Tag.TAG_COMPOUND), fuel, registries);
        com.cybersicilian.exile_core.part.Waits.heard(this);
        energy = tag.getInt("energy");
        kindling = tag.getInt("kindling");
        burnLeft = tag.getInt("burn_left");
        burnTotal = tag.getInt("burn_total");
        fired = tag.getBoolean("fired"); damped = tag.getBoolean("damped");
        int[] b = tag.getIntArray("box");
        box = b.length == 6 ? new Chamber.Box(b[0], b[1], b[2], b[3], b[4], b[5]) : null;
    }

    private static ListTag saveList(List<ItemStack> list, HolderLookup.Provider registries) {
        ListTag out = new ListTag();
        for (ItemStack s : list) if (!s.isEmpty()) out.add(s.save(registries));
        return out;
    }

    private static void loadList(ListTag in, List<ItemStack> into, HolderLookup.Provider registries) {
        into.clear();
        for (int i = 0; i < in.size(); i++) ItemStack.parse(registries, in.getCompound(i)).ifPresent(into::add);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    /** The sneak-look slip (docs/diegetic-tells.md, layer 4): pieces against room, fuel against need, time left once lit. */
    @Override
    public List<Tell.Figure> figures() {
        List<Tell.Figure> out = new ArrayList<>();
        out.add(new Tell.Figure(Tell.Figure.COUNT, pieces.isEmpty() ? new ItemStack(Items.CLAY_BALL) : pieces.get(0).copyWithCount(1),
                net.minecraft.network.chat.Component.literal(count() + "/" + capacity())));
        if (lit()) out.add(Tell.Figure.of(Tell.Figure.TIME, Items.CLOCK, Tell.Figure.time(burnLeft)));
        else out.add(Tell.Figure.of(Tell.Figure.FUEL, Items.CHARCOAL, energy + "/" + need()));
        return out;
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        if (lit()) return Tell.Dial.of(Cue.Gauge.PROGRESS, progress(), pieces);
        return pieces.isEmpty() ? null : Tell.Dial.of(Cue.Gauge.FILL, count() / (double) capacity(), pieces);
    }
}
