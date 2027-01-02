package com.cybersicilian.exile_core.smelting;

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
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.StockLine;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.google.gson.JsonArray;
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
import net.minecraft.world.phys.Vec3;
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
 * The formed sintering furnace (#3294, {@code exile/multiblocks/sintering_furnace.json}; design-calls-ages.md A9/A11):
 * Act 9's Orbital Age multiblock building, uniting the compaction press and plasma arc hearth. Powder loads on the
 * press controller; each sintering batch spends {@code argon_mb} of argon ({@code #c:argon}) from the gas manifold and
 * {@code fe} from the power port, and lays the sintered ingots on the cooling output chute
 * ({@code properties.sintering_furnace.recipes}, first match wins).
 *
 * <ul>
 *   <li><b>Gas manifold</b> ({@code gas}): a bucket or pipe of argon fills it; an empty hand reads it.</li>
 *   <li><b>Press bay</b> ({@code press}, the controller): sinterable powder loads, one kind at a time; what doesn't
 *       sinter knocks with {@link Why#WRONG_TOOL}.</li>
 *   <li><b>Output chute</b> ({@code output}): an empty hand takes the sintered ingots; funnels and hoppers take them
 *       too.</li>
 *   <li><b>Power port</b> ({@code power}): an FE port; an empty hand reads the charge.</li>
 * </ul>
 * Unformed, the press's powder and the chute's ingots drop; the argon and the charge are lost with the frame.
 */
public final class SinteringFurnace implements StockMachine, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sintering_furnace");
    public static final String GAS = "gas", PRESS = "press", OUTPUT = "output", POWER = "power", RAM = "ram";
    public static final TagKey<Fluid> ARGON = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "argon"));
    static final String STOCK = "sinter", GAS_KEY = "argon", CHARGE = "charge", NEXT = "next";
    static final int DEFAULT_TICKS = 600, CHECK_TICKS = 10;
    static final int PRESS_CAP = 128, OUTPUT_SLOTS = 6, TANK_MB = 8000;
    static final int DEFAULT_ARGON = 100, DEFAULT_FE = 48000;
    public static final SinteringFurnace INSTANCE = new SinteringFurnace();

    /** One sintering recipe from {@code properties.sintering_furnace.recipes}. */
    public record Recipe(ItemStack output, int inCount, int argonMb, int fe) {}

    private SinteringFurnace() {}

    /** Registers itself and its faces on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedFluidFaces.register(INSTANCE, (m, level, part) -> GAS.equals(part) ? gasTank(m) : null);
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> (POWER.equals(part) || RAM.equals(part)) ? charge(m) : null);
        }
    }

    static JsonObject spec() {
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "sintering_furnace", new JsonObject()))
                .orElseGet(JsonObject::new);
    }

    /** Base ticks between sintering cycles, before speed upgrades. */
    public static int baseTicks() { return Math.max(20, GsonHelper.getAsInt(spec(), "ticks", DEFAULT_TICKS)); }

    /** Default argon per batch, mB. */
    public static int defaultArgonMb() { return Math.max(1, GsonHelper.getAsInt(spec(), "argon_mb", DEFAULT_ARGON)); }

    /** Default FE per batch. */
    public static int defaultFe() { return Math.max(0, GsonHelper.getAsInt(spec(), "fe", DEFAULT_FE)); }

    /** The sintering recipe matching {@code powder}, or empty when it doesn't sinter here. */
    public static Optional<Recipe> match(ItemStack powder) {
        if (powder.isEmpty()) return Optional.empty();
        int fallbackArgon = defaultArgonMb();
        int fallbackFe = defaultFe();
        for (JsonElement e : GsonHelper.getAsJsonArray(spec(), "recipes", new JsonArray())) {
            if (!e.isJsonObject()) continue;
            JsonObject row = e.getAsJsonObject();
            String in = GsonHelper.getAsString(row, "in", "");
            boolean hit = in.startsWith("#")
                    ? powder.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(in.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(powder.getItem()).toString().equals(in);
            if (!hit) continue;
            Item out = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(row, "out", "minecraft:air")));
            if (out == Items.AIR) return Optional.empty();
            int inCount = Math.max(1, GsonHelper.getAsInt(row, "in_count", 1));
            int outCount = Math.max(1, GsonHelper.getAsInt(row, "out_count", 1));
            int argonMb = Math.max(1, GsonHelper.getAsInt(row, "argon_mb", fallbackArgon));
            int fe = Math.max(0, GsonHelper.getAsInt(row, "fe", fallbackFe));
            return Optional.of(new Recipe(new ItemStack(out, outCount), inCount, argonMb, fe));
        }
        return Optional.empty();
    }

    public static FormedFluidFaces.Tank gasTank(FormedMachine m) {
        return new FormedFluidFaces.Tank(m, GAS_KEY, TANK_MB, f -> f.defaultFluidState().is(ARGON), FormedFluidFaces.Way.IN);
    }

    static FormedEnergyFaces.Charge charge(FormedMachine m) {
        int fe = Math.max(1, defaultFe());
        return new FormedEnergyFaces.Charge(m, CHARGE, 8 * fe, fe);
    }

    public static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, OUTPUT_SLOTS, m.level().registryAccess()).mixed(OrderBook.enabled(m));
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, PRESS, OUTPUT);
        m.changed();
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (GAS.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, argon(m) / (double) TANK_MB, new ItemStack(Items.BUCKET)));
        if (POWER.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, charged(m), new ItemStack(Items.REDSTONE)));
        if (!OUTPUT.equals(part)) return null;
        List<ItemStack> out = stock(m).table();
        return out.isEmpty() ? null : Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Take(out.get(0).copy()));
    }

    static int argon(FormedMachine m) {
        var held = FormedFluidFaces.Tank.held(m, GAS_KEY);
        return !held.isEmpty() && held.getFluid().defaultFluidState().is(ARGON) ? held.getAmount() : 0;
    }

    static double charged(FormedMachine m) {
        FormedEnergyFaces.Charge c = charge(m);
        return FormedEnergyFaces.Charge.stored(m, CHARGE) / (double) Math.max(1, c.capacity());
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (GAS.equals(part)) {
            if (stack.isEmpty()) {
                if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, argon(m) / (double) TANK_MB, new ItemStack(Items.BUCKET));
            } else if (!FluidUtil.interactWithFluidHandler(player, hand, gasTank(m)) && sp != null) {
                Cue.no(sp, at, argon(m) >= TANK_MB ? Why.FULL : Why.WRONG_TOOL);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (POWER.equals(part)) {
            if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FUEL, charged(m), new ItemStack(Items.REDSTONE));
            return ItemInteractionResult.CONSUME;
        }
        if (OUTPUT.equals(part)) {
            if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            FormedStock s = stock(m);
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack ingot : lifted) if (!player.getInventory().add(ingot)) player.drop(ingot, false);
            save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        if (!PRESS.equals(part) || stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        FormedStock s = stock(m);
        if (load(m, s, stack) == 0 && sp != null) {
            if (match(stack).isEmpty()) Cue.no(sp, at, Why.WRONG_TOOL);
            else if (!s.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, s.kind().copyWithCount(1));
            else Cue.no(sp, at, Why.FULL);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Loads what of {@code stack} the press takes (only sinterable powder); returns how many went in. */
    public static int load(FormedMachine m, FormedStock s, ItemStack stack) {
        int moved = INSTANCE.ports(m).load(s, stack, false);
        return moved;
    }

    @Override public StockPort ports(FormedMachine m) {
        return new StockPort(PRESS, OUTPUT, OUTPUT_SLOTS, () -> stock(m), s -> save(m, s),
                item -> match(item).isPresent(), () -> MachinePanels.upgrades(m).stats().scaled(PRESS_CAP));
    }

    @Override public float progress(FormedMachine m) {
        return PanelReadings.progress(m, NEXT, baseTicks());
    }

    @Override
    public boolean ticks() { return true; }

    @Override public QueuedProcessor.Line production(FormedMachine m) {
        var s = stock(m);
        int before = s.made();
        var tooling=new SinterTools.Stroke(m,s);
        var line = new StockLine(m, s, "batches", null, 1, PanelReadings.period(m, baseTicks()), CHARGE, GAS_KEY,
                input -> match(input).isPresent(),
                (input, plan, n) -> match(input).map(r -> new StockLine.Cost(r.inCount(),
                        List.of(r.output().copy()), r.fe(), r.argonMb())).orElse(null),
                n -> {
                    MachineRecord.add(m, s.made() - before);
                    tooling.finish(s);
                    save(m, s);
                    soundBatch(m);
                });
        // StockLine checks the amount; old or edited saves may contain a different fluid.
        return new QueuedProcessor.Line() {
            @Override public String unit() { return line.unit(); }
            @Override public int plans() { return line.plans(); }
            @Override public int selected() { return line.selected(); }
            @Override public net.minecraft.network.chat.Component name(int plan) { return line.name(plan); }
            @Override public boolean accepts(ItemStack stack) { return line.accepts(stack); }
            @Override public List<ItemStack> inputs() { return line.inputs(); }
            @Override public QueuedProcessor.Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
                var preview = line.pass(plan, filter, budget, target, false);
                if (preview.status() == com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.READY
                        && argon(m) == 0)
                    return QueuedProcessor.Pass.stop(com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.FLUID);
                if (preview.status()!=com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.READY) return preview;
                var permit=tooling.admit(execute);
                if (permit!=com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.READY)
                    return QueuedProcessor.Pass.stop(permit);
                return execute?line.pass(plan,filter,budget,target,true):preview;
            }
            @Override public void finish(int units) { line.finish(units); }
        };
    }

    @Override public int maxPanelLanes() { return 8; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        SinterTools.tick(m,level);
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        var ups = MachinePanels.upgrades(m).stats();
        PanelReadings.schedule(m, NEXT, now, ups.ticks(baseTicks()));
        if (OrderBook.enabled(m)) OrderBook.run(m);
        else if (MachineSettings.running(m)) sinter(m, PanelControl.jobs(m, ups.jobs()));
    }

    /**
     * Runs up to {@code jobs} sintering batches off the press, each spending its argon and FE and laying the sintered
     * output on the chute. Stops at the first batch short of powder, argon, power or output room. Returns items made.
     */
    public static int sinter(FormedMachine m, int jobs) {
        FormedStock s = stock(m);
        var tooling=new SinterTools.Stroke(m,s);
        var input = new ProcessWork.Batch();
        var output = new ProcessWork.Batch();
        int made = 0;
        for (int i = 0; i < Math.max(1, jobs) && s.count() > 0; i++) {
            Recipe r = match(s.kind()).orElse(null);
            if (r == null || s.count() < r.inCount()) break;
            ItemStack out = r.output().copy();
            if (argon(m) < r.argonMb() || FormedEnergyFaces.Charge.stored(m, CHARGE) < r.fe() || !s.fits(List.of(out))) break;
            if (tooling.admit(true)!=com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.READY) break;
            if (r.fe() > 0 && !FormedEnergyFaces.Charge.spend(m, CHARGE, r.fe())) break;
            input.fluid(FormedFluidFaces.Tank.use(m, GAS_KEY, r.argonMb()),r.argonMb()).add(s.kind(),r.inCount());
            output.add(out);
            s.use(r.inCount());
            s.lay(out);
            made += out.getCount();
        }
        if (made == 0) return 0;
        ProcessWork.commit(m,PanelReadings.period(m,baseTicks()),input,output);
        MachineRecord.add(m, made);
        tooling.finish(s);
        save(m, s);
        soundBatch(m);
        return made;
    }

    /** Both production paths emit one feed stroke and heat cue per successful batch group.
     * On the classic furnace the controller is behind four rows of refractory housing. */
    private static void soundBatch(FormedMachine m) {
        var origin = m.controllerPos();
        var at = MachinePlates.of(m.data())
                .map(plate -> plate.soundPosition(origin.offset(plate.control())))
                .orElseGet(() -> Vec3.atCenterOf(origin));
        m.level().playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, .65f, .85f);
        m.level().playSound(null, at.x, at.y, at.z, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1f, .85f);
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(OUTPUT_SLOTS));
        PanelReadings.schedule(m, NEXT, m.level().getGameTime(), baseTicks());
    }

    @Override public void unloaded(FormedMachine m) { SinterTools.release(m); }

    @Override
    public void unforming(FormedMachine m) {
        SinterTools.release(m);
        com.cybersicilian.exile_core.multiblock.form.ServiceReserve.recover(m,CHARGE,GAS_KEY);
        Level level = m.level();
        FormedStock s = stock(m);
        BlockPos at = m.controllerPos();
        for (ItemStack p : s.clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, p);
        for (ItemStack out : s.lift(-1)) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, out);
        for (var item:SinterTools.hot(m).lift(-1)) Containers.dropItemStack(level,at.getX()+.5,at.getY()+1,at.getZ()+.5,item);
        m.data().remove("sinter_cooling");
        m.data().remove(STOCK);
    }

    /** The output chute's first stack, for tests and panels; empty when none. */
    static Optional<ItemStack> firstOutput(FormedMachine m) {
        List<ItemStack> t = stock(m).table();
        return t.isEmpty() ? Optional.empty() : Optional.of(t.get(0).copy());
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return SinterTools.gauges(m,PanelReadings.supplies(gasTank(m),charge(m),"argon"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        var issue=SinterTools.issue(m);
        if (issue!=null && MachineSettings.running(m)) return issue;
        if (OrderBook.enabled(m)) return OrderBook.state(m);
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var stock = stock(m);
        var job = match(stock.kind()).orElse(null);
        if (job == null) return PanelReadings.need(m, PRESS, Items.AIR, "powder");
        if (stock.count() < job.inCount()) return PanelReadings.need(m, PRESS, stock.kind().getItem(),
                "short", job.inCount() - stock.count(), stock.kind().getHoverName());
        if (!stock.fits(List.of(job.output()))) return PanelReadings.full(m, OUTPUT);
        if (argon(m) < job.argonMb()) return PanelReadings.need(m, GAS, Items.BUCKET, "argon_short", job.argonMb() - argon(m));
        if (charge(m).getEnergyStored() < job.fe()) return PanelReadings.need(m, POWER, Items.REDSTONE, "fe_short", PhysicalUnits.stored(job.fe() - charge(m).getEnergyStored()));
        return PanelReadings.making(job.output());
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        var input = stock(m).kind();
        return match(input).map(job -> PanelReadings.inlet(
                PanelReadings.batch(input.copyWithCount(job.inCount()), job.output(), PanelReadings.period(m, baseTicks()),
                        PanelControl.jobs(m, PanelReadings.stats(m).jobs()), job.fe(), job.argonMb(), "argon"), gasTank(m), List.of(ARGON)))
                .orElse(MachinePanel.Recipe.NONE);
    }
}
