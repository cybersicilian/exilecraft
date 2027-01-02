package com.cybersicilian.exile_core.chemistry.dissolving;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.StockLine;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import net.minecraft.network.chat.Component;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * The formed dissolving plant (#2343, {@code exile/multiblocks/dissolving_plant.json}; processing-ladders.md § Ore): Act 9,
 * the Moon's new metals. An acid tank, a washer and a crystallizer column. Ore loads on the washer; each dissolving takes
 * {@code acid_mb} of hydrochloric acid ({@code #c:hydrochloric_acid}) from the tank and {@code fe} from the power port,
 * and lays one dust of its metal on the column: wolframite or tungsten ore to tungsten powder, bauxite to aluminium dust
 * ({@code properties.dissolving_plant.dissolves}, first match wins). One ore, one dust: new metals, never a multiplier.
 *
 * <ul>
 *   <li><b>Tank</b>: a bucket of acid pours in (pipes fill it too); an empty hand reads it.</li>
 *   <li><b>Washer</b> (the controller): ore loads, one kind at a time; what doesn't dissolve knocks with
 *       {@link Why#WRONG_TOOL}.</li>
 *   <li><b>Column</b>: an empty hand takes the dust; funnels and hoppers take it too.</li>
 *   <li><b>Power</b>: an FE port; an empty hand reads the charge.</li>
 * </ul>
 * Unformed, the washer's ore and the column's dust drop; the acid and the charge are lost with the frame.
 */
public final class DissolvingPlant implements StockMachine, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dissolving_plant");
    public static final String TANK = "tank", WASHER = "washer", COLUMN = "column", POWER = "power";
    public static final TagKey<Fluid> ACID = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "hydrochloric_acid"));
    static final String STOCK = "dissolve", ACID_KEY = "acid", CHARGE = "charge", NEXT = "next";
    /** Ticks between dissolvings, before speed upgrades. */
    static final int BASE_TICKS = 100;
    static final int CHECK_TICKS = 10;
    /** Ores a dissolving takes, before jobs upgrades. */
    public static final int BATCH = 2;
    static final int WASHER_CAP = 128, COLUMN_SLOTS = 6, TANK_MB = 8000;
    static final int DEFAULT_ACID = 250, DEFAULT_FE = 4000;
    public static final DissolvingPlant INSTANCE = new DissolvingPlant();

    private DissolvingPlant() {}

    /** Registers itself and its faces on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedFluidFaces.register(INSTANCE, (m, level, part) -> TANK.equals(part) ? new LeachFeed.Valve(m) : null);
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER.equals(part) ? charge(m) : null);
        }
    }

    static JsonObject spec() {
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "dissolving_plant", new JsonObject()))
                .orElseGet(JsonObject::new);
    }

    /** Acid a dissolving takes, mB. */
    public static int acidPerOre() { return Math.max(1, GsonHelper.getAsInt(spec(), "acid_mb", DEFAULT_ACID)); }

    /** FE a dissolving takes. */
    public static int fePerOre() { return Math.max(0, GsonHelper.getAsInt(spec(), "fe", DEFAULT_FE)); }

    /** The dust one {@code ore} recrystallises into, or empty when it doesn't dissolve. */
    public static ItemStack product(ItemStack ore) {
        if (ore.isEmpty()) return ItemStack.EMPTY;
        for (JsonElement e : GsonHelper.getAsJsonArray(spec(), "dissolves", new com.google.gson.JsonArray())) {
            if (!e.isJsonObject()) continue;
            JsonObject row = e.getAsJsonObject();
            String match = GsonHelper.getAsString(row, "ore", "");
            boolean hit = match.startsWith("#")
                    ? ore.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(match.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(ore.getItem()).toString().equals(match);
            if (!hit) continue;
            Item out = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(row, "out", "minecraft:air")));
            return out == Items.AIR ? ItemStack.EMPTY : new ItemStack(out);
        }
        return ItemStack.EMPTY;
    }

    public static FormedFluidFaces.Tank tank(FormedMachine m) {
        return new FormedFluidFaces.Tank(m, ACID_KEY, TANK_MB, f -> f.defaultFluidState().is(ACID), FormedFluidFaces.Way.IN);
    }

    static FormedEnergyFaces.Charge charge(FormedMachine m) {
        int fe = Math.max(1, fePerOre());
        return new FormedEnergyFaces.Charge(m, CHARGE, 16 * fe, 2 * fe);
    }

    public static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, COLUMN_SLOTS, m.level().registryAccess()).mixed(OrderBook.enabled(m));
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, WASHER, COLUMN);
        m.changed();
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (TANK.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, acid(m) / (double) TANK_MB, new ItemStack(Items.BUCKET)));
        if (POWER.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, charged(m), new ItemStack(Items.REDSTONE)));
        if (!COLUMN.equals(part)) return null;
        List<ItemStack> dust = stock(m).table();
        return dust.isEmpty() ? null : Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Take(dust.get(0).copy()));
    }

    static int acid(FormedMachine m) { return FormedFluidFaces.Tank.held(m, ACID_KEY).getAmount(); }

    static double charged(FormedMachine m) {
        FormedEnergyFaces.Charge c = charge(m);
        return FormedEnergyFaces.Charge.stored(m, CHARGE) / (double) Math.max(1, c.capacity());
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (TANK.equals(part)) {
            if (stack.isEmpty()) {
                if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, acid(m) / (double) TANK_MB, new ItemStack(Items.BUCKET));
            } else if (!FluidUtil.interactWithFluidHandler(player, hand, new LeachFeed.Valve(m)) && sp != null) {
                Cue.no(sp, at, acid(m) >= TANK_MB ? Why.FULL : Why.WRONG_TOOL);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (POWER.equals(part)) {
            if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FUEL, charged(m), new ItemStack(Items.REDSTONE));
            return ItemInteractionResult.CONSUME;
        }
        if (COLUMN.equals(part)) {
            if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            FormedStock s = stock(m);
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack d : lifted) if (!player.getInventory().add(d)) player.drop(d, false);
            save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        if (!WASHER.equals(part) || stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        FormedStock s = stock(m);
        if (load(m, s, stack) == 0 && sp != null) {
            if (product(stack).isEmpty()) Cue.no(sp, at, Why.WRONG_TOOL);
            else if (!s.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, s.kind().copyWithCount(1));   // another ore is in
            else Cue.no(sp, at, Why.FULL);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Loads what of {@code stack} the washer takes (only ore that dissolves); how many went in. */
    public static int load(FormedMachine m, FormedStock s, ItemStack stack) {
        int moved = INSTANCE.ports(m).load(s, stack, false);
        return moved;
    }

    @Override public StockPort ports(FormedMachine m) {
        return new StockPort(WASHER, COLUMN, COLUMN_SLOTS, () -> stock(m), s -> save(m, s),
                item -> !product(item).isEmpty(), () -> MachinePanels.upgrades(m).stats().scaled(WASHER_CAP));
    }

    @Override public float progress(FormedMachine m) {
        return PanelReadings.progress(m, NEXT, BASE_TICKS);
    }

    private StockLine line(FormedMachine m) {
        var s = stock(m);
        return new StockLine(m, s, "ores", null, BATCH, PanelReadings.period(m, BASE_TICKS),
                CHARGE, ACID_KEY, input -> !product(input).isEmpty(),
                (input, plan, n) -> {
                    var dust = product(input);
                    if (dust.isEmpty() || n > Integer.MAX_VALUE / Math.max(1, acidPerOre())
                            || (fePerOre() > 0 && n > Integer.MAX_VALUE / fePerOre())) return null;
                    return new StockLine.Cost(n, List.of(dust.copyWithCount(n)),
                            n * fePerOre(), n * acidPerOre());
                }, n -> {
                    MachineRecord.add(m, n);
                    save(m, s);
                    m.level().playSound(null, m.controllerPos(), SoundEvents.BREWING_STAND_BREW,
                            SoundSource.BLOCKS, 0.6f, 0.7f);
                });
    }

    @Override public QueuedProcessor.Line production(FormedMachine m) {
        return new QueuedProcessor.Line() {
            @Override public String unit() { return "ores"; }
            @Override public Component name(int plan) { return Component.translatable("exile_core.machine.production.dissolve"); }
            @Override public boolean accepts(ItemStack stack) { return !product(stack).isEmpty(); }
            @Override public List<ItemStack> inputs() { return line(m).inputs(); }

            @Override public QueuedProcessor.Pass pass(int plan,ItemStack filter,int budget,int target,boolean execute) {
                if (plan!=0 || budget<=0) return QueuedProcessor.Pass.stop(Status.RECIPE);
                if (LeachFeed.active(m) || LeachFeed.blocked(m)) return QueuedProcessor.Pass.stop(Status.FULL);
                var held=FormedFluidFaces.Tank.held(m,ACID_KEY);
                if (!held.isEmpty() && !held.getFluid().defaultFluidState().is(ACID))
                    return QueuedProcessor.Pass.stop(Status.FLUID);
                var selected=line(m);
                var quote=selected.pass(plan,filter,budget,target,false);
                if (!execute) return quote;
                if (quote.status()==Status.FLUID && held.isEmpty()) {
                    // Import only for an admissible order. Never retain a stock snapshot across a pipe callback.
                    var stock=selected.stock();
                    for (int i=0;i<stock.kinds();i++) {
                        var ore=stock.kind(i);
                        if (!filter.isEmpty() && !ItemStack.isSameItemSameComponents(filter,ore)) continue;
                        var out=product(ore);
                        if (out.isEmpty() || target>0 && stock.onTable(out)>=target) continue;
                        if (!stock.fits(List.of(out))) return QueuedProcessor.Pass.stop(Status.FULL);
                        if (!LeachFeed.pull(m,ore.copyWithCount(1))) return QueuedProcessor.Pass.stop(
                                LeachFeed.blocked(m)?Status.FULL:Status.FLUID);
                        if (!MachineSettings.running(m) || !OrderBook.enabled(m))
                            return QueuedProcessor.Pass.stop(Status.PAUSED);
                        selected=line(m);
                        break;
                    }
                }
                if (LeachFeed.active(m) || LeachFeed.blocked(m)) return QueuedProcessor.Pass.stop(Status.FULL);
                var pass=selected.pass(plan,filter,budget,target,true);
                // Persist this washer's payment before another lane can access a remote tank.
                if (pass.units()>0) selected.finish(pass.units());
                return pass;
            }
        };
    }

    @Override public int maxPanelLanes() { return 8; }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        // A fluid callback must not advance the deadline or enter the scheduler.
        if (!(m.level() instanceof ServerLevel level) || LeachFeed.active(m)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        var ups = MachinePanels.upgrades(m).stats();
        PanelReadings.schedule(m, NEXT, now, ups.ticks(BASE_TICKS));
        if (OrderBook.enabled(m)) OrderBook.run(m,ups.jobs());
        else if (MachineSettings.running(m) && !LeachFeed.blocked(m)) {
            boolean ready = acid(m) > 0 || LeachFeed.pull(m);
            if (ready && !LeachFeed.blocked(m)) dissolve(m, ups.jobs());
        }
    }

    /**
     * One dissolving: up to {@code jobs} x {@link #BATCH} ores off the washer, each spending its acid and power, one dust
     * each onto the column. Stops at the first ore short of acid, power or room. Returns the dust made.
     */
    public static int dissolve(FormedMachine m, int jobs) {
        if (LeachFeed.active(m) || LeachFeed.blocked(m)) return 0;
        FormedStock s = stock(m);
        ItemStack dust = product(s.kind());
        if (dust.isEmpty()) return 0;
        var ore=s.kind();
        var input=new ProcessWork.Batch();
        int acidMb = acidPerOre(), fe = fePerOre(), made = 0;
        for (int i = 0; i < Math.max(1, jobs) * BATCH && s.count() > 0; i++) {
            if (acid(m) < acidMb || FormedEnergyFaces.Charge.stored(m, CHARGE) < fe || !s.fits(List.of(dust.copy()))) break;
            if (fe > 0 && !FormedEnergyFaces.Charge.spend(m, CHARGE, fe)) break;
            input.fluid(FormedFluidFaces.Tank.use(m, ACID_KEY, acidMb),acidMb);
            s.use(1);
            s.lay(dust.copy());
            made++;
        }
        if (made == 0) return 0;
        ProcessWork.commit(m,PanelReadings.period(m,BASE_TICKS),input.add(ore,made),new ProcessWork.Batch().add(dust,made));
        MachineRecord.add(m, made);
        save(m, s);
        m.level().playSound(null, m.controllerPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6f, 0.7f);
        return made;
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(COLUMN_SLOTS));
        PanelReadings.schedule(m, NEXT, m.level().getGameTime(), BASE_TICKS);
    }

    @Override
    public void unforming(FormedMachine m) {
        com.cybersicilian.exile_core.multiblock.form.ServiceReserve.recover(m,CHARGE,ACID_KEY);
        com.cybersicilian.exile_core.multiblock.form.ServiceReserve.returnToTank(m,
                FormedFluidFaces.Tank.use(m, LeachFeed.RECOVERY, Integer.MAX_VALUE));
        Level level = m.level();
        FormedStock s = stock(m);
        BlockPos at = m.controllerPos();
        for (ItemStack o : s.clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, o);
        for (ItemStack d : s.lift(-1)) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, d);
        m.data().remove(STOCK);
    }

    /** The column's first stack, for tests and panels; empty when none. */
    static Optional<ItemStack> firstDust(FormedMachine m) {
        List<ItemStack> t = stock(m).table();
        return t.isEmpty() ? Optional.empty() : Optional.of(t.get(0).copy());
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return PanelReadings.supplies(tank(m), charge(m), "acid");
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (LeachFeed.blocked(m)) return PanelReadings.full(m, TANK);
        if (OrderBook.enabled(m)) return OrderBook.state(m);
        var stock = stock(m);
        var dust = product(stock.kind());
        if (dust.isEmpty()) return PanelReadings.need(m, WASHER, Items.AIR, "ore");
        if (!stock.fits(List.of(dust))) return PanelReadings.full(m, COLUMN);
        if (acid(m) < acidPerOre()) return PanelReadings.need(m, TANK, Items.BUCKET, "acid_low", acidPerOre());
        if (charge(m).getEnergyStored() < fePerOre()) return PanelReadings.need(m, POWER, Items.REDSTONE, "fe_low", PhysicalUnits.stored(fePerOre()));
        return PanelReadings.making(dust);
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        var ore = stock(m).kind();
        return PanelReadings.batch(ore, product(ore), PanelReadings.period(m, BASE_TICKS),
                BATCH * PanelReadings.stats(m).jobs(), fePerOre(), acidPerOre(), "acid");
    }
}
