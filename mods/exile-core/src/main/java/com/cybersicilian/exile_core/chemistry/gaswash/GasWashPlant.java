package com.cybersicilian.exile_core.chemistry.gaswash;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.dressing.OreFlows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.SharedSupply;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * The formed gas-wash plant (#2340, one plant by #2490 M10; processing-ladders.md § Ore): Act 6. A gas manifold, a
 * reaction drum and an output chute, with a power port. Raw ore (or ore) loads in the drum; each wash takes
 * {@code gas_mb} of gas from the manifold and {@code fe} from the port and lays its smelted metal on the chute:
 * {@code oxygen_yield} (3) with oxygen, {@code acid_yield} (4) with hydrochloric acid with a pump on the manifold. The manifold takes
 * acid only with the pump fitted. Pipes can recover leftover gas even when the pump is gone. Only listed primary ores with a matching furnace metal qualify.
 *
 * <ul>
 *   <li><b>Manifold</b>: a bucket pours in (pipes fill it too); an empty hand reads it.</li>
 *   <li><b>Drum</b> (the controller): ore loads, one kind at a time; what doesn't smelt knocks with {@link Why#WRONG_TOOL}.</li>
 *   <li><b>Chute</b>: an empty hand takes the metal; funnels and hoppers take it too.</li>
 *   <li><b>Power</b>: an FE port; an empty hand reads the charge.</li>
 * </ul>
 * Unformed, the drum's ore and the chute's metal drop; the gas and the charge are lost with the frame.
 */
public final class GasWashPlant implements StockMachine, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gas_wash_plant");
    public static final String MANIFOLD = "manifold", DRUM = "drum", CHUTE = "chute", POWER = "power";
    public static final TagKey<Fluid> OXYGEN = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "oxygen"));
    public static final TagKey<Fluid> ACID = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "hydrochloric_acid"));
    static final String STOCK = "wash", GAS = "gas", CHARGE = "charge", NEXT = "next";
    static final int BASE_TICKS = 100, CHECK_TICKS = 10, DRUM_CAP = 128, CHUTE_SLOTS = 9;
    public static final int TANK_MB = 8000;
    /** Ores a wash takes, before jobs upgrades. */
    public static final int BATCH = 2;
    public static final GasWashPlant INSTANCE = new GasWashPlant();

    private GasWashPlant() {}

    /** Registers itself and its faces on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedFluidFaces.register(INSTANCE, (m, level, part) -> MANIFOLD.equals(part) ? manifold(m) : null);
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER.equals(part) ? charge(m) : null);
        }
    }

    static JsonObject spec() {
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "gas_wash", new JsonObject()))
                .orElseGet(JsonObject::new);
    }

    public record Charge(int mb, int fe, int oxygen, int acid) {
        public static Charge read(JsonObject data) {
            return new Charge(Math.max(1, GsonHelper.getAsInt(data, "gas_mb", 250)),
                    Math.max(1, GsonHelper.getAsInt(data, "fe", 2000)),
                    Math.clamp(GsonHelper.getAsInt(data, "oxygen_yield", 3), 1, 64),
                    Math.clamp(GsonHelper.getAsInt(data, "acid_yield", 4), 1, 64));
        }
    }

    public static Charge cost() { return Charge.read(spec()); }
    public static int gasPerOre() { return cost().mb(); }
    public static int fePerOre() { return cost().fe(); }
    public static int oxygenYield() { return cost().oxygen(); }
    public static int acidYield() { return cost().acid(); }

    /** Only the mounted specialist fitting changes accepted stock. */
    public static boolean acidGrade(FormedMachine m) {
        return Fittings.fitted(m, "acid").isPresent();
    }

    /** The metal one {@code ore} smelts to (one of it), or empty when the drum doesn't take it. */
    public static ItemStack metal(Level level, ItemStack ore) {
        return OreFlows.gasMetal(level, ore);
    }

    public static FormedFluidFaces.Tank manifold(FormedMachine m) {
        return new FormedFluidFaces.Tank(m, GAS, TANK_MB,
                f -> f.defaultFluidState().is(OXYGEN) || (f.defaultFluidState().is(ACID) && acidGrade(m)), FormedFluidFaces.Way.BOTH);
    }

    static FormedEnergyFaces.Charge charge(FormedMachine m) {
        int fe = Math.max(1, fePerOre());
        return new FormedEnergyFaces.Charge(m, CHARGE, 16 * fe, 2 * fe);
    }

    public static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, CHUTE_SLOTS, m.level().registryAccess()).mixed(OrderBook.enabled(m));
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, DRUM, CHUTE);
        m.changed();
    }

    static FluidStack gas(FormedMachine m) { return FormedFluidFaces.Tank.held(m, GAS); }

    static SharedSupply supply(FormedMachine m) {
        return new SharedSupply(Bays.line(m), GAS, CHARGE, false);
    }

    static FluidStack available(SharedSupply supply, boolean graded) {
        return supply.fluid(g -> yieldFor(g, graded) > 0);
    }

    static double charged(FormedMachine m) {
        return FormedEnergyFaces.Charge.stored(m, CHARGE) / (double) Math.max(1, charge(m).capacity());
    }

    /** The yield a wash with the gas now in the manifold gives: acid at the grade, else oxygen; 0 with neither. */
    public static int yieldNow(FormedMachine m, boolean graded) {
        return yieldFor(available(supply(m), graded), graded);
    }

    static int yieldFor(FluidStack g, boolean graded) {
        if (g.isEmpty()) return 0;
        if (g.getFluid().defaultFluidState().is(ACID)) return graded ? acidYield() : 0;
        return g.getFluid().defaultFluidState().is(OXYGEN) ? oxygenYield() : 0;
    }

    private static final String PANEL = "exile_core.gas_wash.panel.";


    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        var supply = supply(m);
        var g = available(supply, acidGrade(m));
        int volume = TANK_MB * supply.line().size();
        var power = charge(m);
        int per = yieldFor(g, acidGrade(m));
        Item icon = g.isEmpty() || g.getFluid().getBucket() == Items.AIR ? Items.BUCKET : g.getFluid().getBucket();
        return List.of(new MachinePanel.Gauge(Cue.Gauge.FILL, icon, Math.min(1f, g.getAmount() / (float) volume),
                        g.getAmount() + "/" + volume, "exile_core.machine.unit.mb", PANEL + "gas"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, (float) charged(m),
                        power.getEnergyStored() + "/" + power.getMaxEnergyStored(), "exile_core.machine_shop.panel.unit.fe", "exile_core.machine_shop.panel.gauge.charge"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.IRON_INGOT, per / (float) Math.max(oxygenYield(), acidYield()),
                        "×" + per, "", PANEL + "yield"));
    }

    private static MachinePanel.State needs(FormedMachine m, String part, String reason, ItemStack stack) {
        var at = m.layout().cellsOf(part).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
        return MachinePanel.State.of(stack.isEmpty() ? MachinePanel.Kind.BLOCKED : MachinePanel.Kind.STARVED,
                Component.translatable(PANEL + reason)).pointing(at, stack);
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (OrderBook.enabled(m)) return OrderBook.state(m);
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var g = available(supply(m), acidGrade(m));
        int per = yieldFor(g, acidGrade(m));
        if (!g.isEmpty() && per == 0) return Fittings.required(m, "acid", PANEL + "pump");
        if (g.getAmount() < gasPerOre()) return needs(m, MANIFOLD, "fill", new ItemStack(Items.BUCKET));
        var s = stock(m);
        var metal = metal(m.level(), s.kind());
        if (metal.isEmpty()) return needs(m, DRUM, "feed", new ItemStack(Items.RAW_IRON));
        if (!s.fits(List.of(metal.copyWithCount(per)))) return needs(m, CHUTE, "full", ItemStack.EMPTY);
        if (charge(m).getEnergyStored() < fePerOre()) return needs(m, POWER, "power", new ItemStack(Items.REDSTONE));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING,
                Component.translatable(PANEL + "washing", g.getHoverName(), per, metal.getHoverName()));
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (MANIFOLD.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, gas(m).getAmount() / (double) TANK_MB, new ItemStack(Items.BUCKET)));
        if (POWER.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, charged(m), new ItemStack(Items.REDSTONE)));
        if (!CHUTE.equals(part)) return null;
        List<ItemStack> out = stock(m).table();
        return out.isEmpty() ? null : Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Take(out.get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (MANIFOLD.equals(part)) {
            if (stack.isEmpty()) {
                if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, gas(m).getAmount() / (double) TANK_MB, new ItemStack(Items.BUCKET));
            } else if (!FluidUtil.interactWithFluidHandler(player, hand, manifold(m)) && sp != null) {
                var fluid = FluidUtil.getFluidContained(stack).orElse(FluidStack.EMPTY);
                if (!fluid.isEmpty() && fluid.getFluid().defaultFluidState().is(ACID) && !acidGrade(m)) {
                    var need = Fittings.required(m, "acid", PANEL + "pump");
                    if (need.at() != null) Cue.want(sp, need.at(), need.wanted());
                    else Cue.no(sp, at, Why.WRONG_TOOL);
                } else Cue.no(sp, at, gas(m).getAmount() >= TANK_MB ? Why.FULL : Why.WRONG_TOOL);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (!stack.isEmpty() && !DRUM.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (POWER.equals(part)) {
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FUEL, charged(m), new ItemStack(Items.REDSTONE));
            return ItemInteractionResult.CONSUME;
        }
        if (CHUTE.equals(part)) {
            FormedStock s = stock(m);
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty() && sp != null) Cue.no(sp, at, Why.EMPTY);
            for (ItemStack o : lifted) if (!player.getInventory().add(o)) player.drop(o, false);
            if (!lifted.isEmpty()) save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        if (!DRUM.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        FormedStock s = stock(m);
        if (stack.isEmpty()) {
            // A saved drum can contain an old charge that no longer qualifies.
            if (s.count() == 0 || !metal(level, s.kind()).isEmpty())
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            var returned = s.clearBed();
            save(m, s);
            for (var item : returned) player.getInventory().placeItemBackInInventory(item);
            return ItemInteractionResult.CONSUME;
        }
        if (load(m, level, s, stack) == 0 && sp != null) {
            if (metal(level, stack).isEmpty()) Cue.no(sp, at, Why.WRONG_TOOL);
            else if (!s.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, s.kind().copyWithCount(1));   // another ore is in
            else Cue.no(sp, at, Why.FULL);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Loads what of {@code stack} the drum takes (raw ore or ore that smelts); how many went in. */
    public static int load(FormedMachine m, Level level, FormedStock s, ItemStack stack) {
        int moved = access(m, level).load(s, stack, false);
        return moved;
    }

    @Override public StockPort ports(FormedMachine m) {
        return access(m, m.level());
    }

    private static StockPort access(FormedMachine m, Level level) {
        return new StockPort(DRUM, CHUTE, CHUTE_SLOTS, () -> stock(m), s -> save(m, s),
                item -> !metal(level, item).isEmpty(), () -> MachinePanels.upgrades(m).stats().scaled(DRUM_CAP));
    }

    @Override public float progress(FormedMachine m) {
        return PanelReadings.progress(m, NEXT, BASE_TICKS);
    }

    @Override public QueuedProcessor.Line production(FormedMachine m) { return new GasWashLine(m); }
    @Override public int maxPanelLanes() { return 8; }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        var ups = MachinePanels.upgrades(m).stats();
        PanelReadings.schedule(m, NEXT, now, ups.ticks(BASE_TICKS));
        if (OrderBook.enabled(m)) OrderBook.run(m);
        else if (MachineSettings.running(m)) wash(m, ups.jobs(), acidGrade(m));
    }

    /**
     * One wash: up to {@code jobs} x {@link #BATCH} ores out of the drum, each spending its gas and power and laying
     * {@link #yieldNow} of its metal on the chute, at the acid grade or not ({@code graded}, {@link #acidGrade}; GameTests
     * pass their own, as upgrades have their own tests). Stops at the first ore short of gas, power or room. Returns the
     * ores washed.
     */
    public static int wash(FormedMachine m, int jobs, boolean graded) {
        Level level = m.level();
        FormedStock s = stock(m);
        ItemStack metal = metal(level, s.kind());
        var supply = supply(m);
        var gas = available(supply, graded);
        int per = yieldFor(gas, graded);
        if (metal.isEmpty() || per == 0) return 0;
        var ore=s.kind();
        int gasMb = gasPerOre(), fe = fePerOre(), washed = 0;
        for (int i = 0; i < Math.max(1, jobs) * BATCH && s.count() > 0; i++) {
            ItemStack out = metal.copyWithCount(per);
            if (!s.fits(List.of(out.copy())) || !supply.spend(gas, gasMb, fe)) break;
            s.use(1);
            s.lay(out);
            washed++;
        }
        if (washed == 0) return 0;
        ProcessWork.commit(m, PanelReadings.period(m,BASE_TICKS),
                new ProcessWork.Batch().add(ore,washed).fluid(gas,washed*gasMb),
                new ProcessWork.Batch().add(metal,washed*per));
        MachineRecord.add(m, washed * per);
        save(m, s);
        level.playSound(null, m.controllerPos(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.8f, 1f);
        return washed;
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(CHUTE_SLOTS));
        PanelReadings.schedule(m, NEXT, m.level().getGameTime(), BASE_TICKS);
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        FormedStock s = stock(m);
        BlockPos at = m.controllerPos();
        for (ItemStack o : s.clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, o);
        for (ItemStack o : s.lift(-1)) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, o);
        m.data().remove(STOCK);
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        var ore = stock(m).kind();
        if (ore.isEmpty()) return MachinePanel.Recipe.NONE;
        boolean graded = acidGrade(m);
        var gas = available(supply(m), graded);
        int per = yieldFor(gas, graded);
        var out = per > 0 ? metal(m.level(), ore).copyWithCount(per) : ItemStack.EMPTY;
        var batch = PanelReadings.batch(ore, out, PanelReadings.period(m, BASE_TICKS),
                BATCH * PanelReadings.stats(m).jobs(), fePerOre(), gasPerOre(),
                gas.isEmpty() ? "gas" : gas.getFluid().defaultFluidState().is(ACID) ? "acid" : "oxygen");
        return PanelReadings.inlet(batch, manifold(m), graded ? List.of(OXYGEN, ACID) : List.of(OXYGEN));
    }
}
