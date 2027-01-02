package com.cybersicilian.exile_core.chemistry.catalysis;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.multiblock.form.SharedSupply;
import static com.cybersicilian.exile_core.chemistry.catalysis.PlantStores.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Tank;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidUtil;

/** A player seats the original once. The powered plant can then work while its operator is away. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class CatalyticPlant implements FormedBehaviour, MachinePanelSource, QueuedProcessor {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "catalytic_plant");
    static final CatalyticPlant INSTANCE = new CatalyticPlant();
    private static final String KEY = "exile_core.catalysis.", NEXT = "next";
    private static volatile BiPredicate<ServerLevel, String> unlocked = (level, flag) -> false;
    private static MultiblockDefinition cached;
    private static Catalysis rules = new Catalysis(Integer.MAX_VALUE, Map.of());

    private CatalyticPlant() {}

    public static void progression(BiPredicate<ServerLevel, String> check) { unlocked = check; }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        FormBehaviours.register(ID, INSTANCE);
        FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER.equals(part) ? charge(m) : null);
        FormedFluidFaces.register(INSTANCE, (m, level, part) -> switch (part) {
            case TANK -> carrier(m);
            case OUT -> product(m);
            default -> null;
        });
        FormedItemFaces.register(INSTANCE, (m, level, part) -> face(m, part));
    }

    /** Re-read on a datapack change. A removed or invalid recipe leaves its original retrievable. */
    static Catalysis rules() {
        var definition = MultiblockTable.INSTANCE.get(ID).orElse(null);
        if (definition != cached) {
            cached = definition;
            rules = new Catalysis(Integer.MAX_VALUE, Map.of());
            if (definition != null) {
                try {
                    rules = Catalysis.read(definition.properties().getAsJsonObject("catalysis"));
                } catch (RuntimeException e) {
                    ExileCore.LOGGER.error("Cannot load catalytic recipes", e);
                }
            }
        }
        return rules;
    }

    static Catalysis.Route route(FormedMachine m) {
        return rules().routes().get(id(held(m, SAMPLE)));
    }

    private static boolean earned(FormedMachine m, String flag) {
        return m.level() instanceof ServerLevel level && unlocked.test(level, flag);
    }

    private static void give(Player p, ItemStack stack) {
        if (!stack.isEmpty() && !p.getInventory().add(stack)) p.drop(stack, false);
    }

    private static void hint(Player p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(KEY + key, args), true);
    }

    /** Neither template slot is a capability. Taking the sample also releases its companion and unused feed. */
    private static void seat(FormedMachine m, ServerPlayer p, String part, ItemStack stack) {
        var current = held(m, part);
        if (stack.isEmpty()) {
            if (current.isEmpty()) {
                var r = route(m);
                if (CATALYST.equals(part) && r != null && r.catalyst() != null)
                    hint(p, "needs", item(r.catalyst()).getHoverName());
                else hint(p, "guide");
                return;
            }
            m.data().remove(part);
            m.data().remove(NEXT);
            if (SAMPLE.equals(part)) {
                var second = held(m, CATALYST);
                m.data().remove(CATALYST);
                var s = stock(m);
                var left = s.clearBed();
                save(m, s);
                give(p, second);
                left.forEach(a -> give(p, a));
            }
            m.changed();
            give(p, current);
            return;
        }
        if (!current.isEmpty()) { hint(p, "occupied"); return; }
        var book = rules();
        boolean first = SAMPLE.equals(part);
        var r = first ? book.routes().get(id(stack)) : route(m);
        if (r == null) { hint(p, "guide"); return; }
        int reached = Acts.of(p);
        if (reached < book.act()) { hint(p, "act", book.act()); return; }
        if (!book.mayInstall(reached, r.sample(), f -> earned(m, f))) { hint(p, "sealed"); return; }
        if (!first && !id(stack).equals(r.catalyst())) {
            if (r.catalyst() == null) hint(p, "single");
            else hint(p, "needs", item(r.catalyst()).getHoverName());
            return;
        }
        m.data().put(part, stack.split(1).save(m.level().registryAccess()));
        m.data().remove(NEXT);
        m.changed();
        if (first && r.catalyst() != null) hint(p, "needs", item(r.catalyst()).getHoverName());
        else hint(p, "cost", r.units(), feedIcon(r).getHoverName(), r.mb(), PhysicalUnits.stored(r.fe()));
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (m.level().isClientSide()) return ItemInteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer p) || p instanceof FakePlayer) return ItemInteractionResult.FAIL;
        switch (part) {
            case SAMPLE, CATALYST -> seat(m, p, part, stack);
            case FEED -> {
                if (stack.isEmpty()) {
                    var s = stock(m);
                    var left = s.clearBed();
                    save(m, s);
                    left.forEach(a -> give(p, a));
                } else {
                    var rest = new Inlet(m).insertItem(0, stack, false);
                    if (rest.getCount() == stack.getCount()) hint(p, "feed");
                    else stack.setCount(rest.getCount());
                }
            }
            case OUT -> {
                if (stack.isEmpty()) {
                    var s = stock(m);
                    var made = s.lift(-1);
                    save(m, s);
                    made.forEach(a -> give(p, a));
                } else FluidUtil.interactWithFluidHandler(p, hand, product(m));
            }
            case TANK -> {
                if (!FluidUtil.interactWithFluidHandler(p, hand, carrier(m))) hint(p, "liquid");
            }
            default -> { return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; }
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override public void unforming(FormedMachine m) {
        var s = stock(m);
        var drops = new java.util.ArrayList<>(s.clearBed());
        drops.addAll(s.lift(-1));
        for (String key : List.of(SAMPLE, CATALYST)) {
            drops.add(held(m, key));
            m.data().remove(key);
        }
        m.data().remove("stock");
        for (var stack : drops) if (!stack.isEmpty()) Block.popResource(m.level(), m.controllerPos().above(), stack);
    }

    private static SharedSupply supply(FormedMachine m) {
        return new SharedSupply(Bays.line(m), LIQUID, POWER, true);
    }

    // The bed is a normal, recoverable block in front of the catalyst window, not
    // controller inventory. Resolve it every time so removal immediately stops work.
    private static BlockPos bedPos(FormedMachine m) { return Bays.at(m, 1, 1, 1); }

    private static boolean bedPresent(FormedMachine m) {
        var at = bedPos(m);
        if (!m.level().isLoaded(at)) return false;
        var id = BuiltInRegistries.BLOCK.getKey(m.level().getBlockState(at).getBlock());
        return id.equals(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "catalyst_window"))
                || id.equals(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tuned_catalyst_window"));
    }

    private static Catalysis.Stop check(FormedMachine m, Catalysis.Route r, FormedStock s, SharedSupply supply) {
        return r.check(f -> earned(m, f), id(held(m, CATALYST)), accepts(r, s.kind()) ? s.count() : 0,
                room(m, s, r), supply.fe(), supply.fluid(f -> true).getAmount());
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        long now = m.level().getGameTime();
        if (!m.data().contains(SAMPLE) || !WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), 5)) return;
        if (!MachineSettings.running(m)) return;
        var r = route(m);
        if (OrderBook.enabled(m)) {
            // A blocked order retries on the normal deadline; no manual fallback.
            if (r != null) {
                var upgrades = MachinePanels.upgrades(m).stats();
                OrderBook.run(m, upgrades.jobs());
                PanelReadings.schedule(m, NEXT, now, upgrades.ticks(r.ticks()));
                m.changed();
            }
            return;
        }
        if (r == null) return;
        var upgrades = MachinePanels.upgrades(m).stats();
        if (!m.data().contains(NEXT) || produce(m, upgrades.jobs()) > 0) {
            PanelReadings.schedule(m, NEXT, now, upgrades.ticks(r.ticks()));
            m.changed();
        }
    }

    @Override public int maxPanelLanes() { return 8; }

    /** Each order must pin the seated original; changing it parks the order. */
    @Override public QueuedProcessor.Line production(FormedMachine m) {
        return new QueuedProcessor.Line() {
            @Override public String unit() { return "catalytic_batches"; }
            @Override public Component name(int plan) {
                var sample = held(m, SAMPLE);
                return sample.isEmpty() ? Component.translatable(KEY + "guide") : sample.getHoverName();
            }
            @Override public boolean accepts(ItemStack stack) {
                return rules().routes().containsKey(id(stack));
            }
            @Override public List<ItemStack> inputs() {
                var sample = held(m, SAMPLE);
                return sample.isEmpty() ? List.of() : List.of(sample.copyWithCount(1));
            }
            @Override public QueuedProcessor.Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
                var sample = held(m, SAMPLE);
                var r = route(m);
                if (plan != 0 || r == null || filter.isEmpty()
                        || !ItemStack.isSameItemSameComponents(sample, filter))
                    return QueuedProcessor.Pass.stop(Status.RECIPE);
                // Fluid and item outputs have different units. Do not guess a stock target.
                if (target > 0) return QueuedProcessor.Pass.stop(Status.GRADE);
                if (budget < 1) return QueuedProcessor.Pass.stop(Status.WAITING);
                if (r.catalyst() != null && !bedPresent(m)) return QueuedProcessor.Pass.stop(Status.CHAMBER);
                var reason = switch (check(m, r, stock(m), supply(m))) {
                    case SEALED -> Status.RECIPE;
                    case CATALYST -> Status.CHAMBER;
                    case FEED -> Status.INPUT;
                    case FULL -> Status.FULL;
                    case POWER -> Status.POWER;
                    case LIQUID -> Status.FLUID;
                    case READY -> Status.READY;
                };
                if (reason != Status.READY) return QueuedProcessor.Pass.stop(reason);
                if (!execute) return QueuedProcessor.Pass.ready(1);
                return produce(m, 1) == 1 ? QueuedProcessor.Pass.ready(1) : QueuedProcessor.Pass.stop(Status.WAITING);
            }
        };
    }

    /** No external inventory callbacks during a batch. Backpressure stops before any resource is spent. */
    static int produce(FormedMachine m, int jobs) {
        var r = route(m);
        if (r == null) return 0;
        if (r.catalyst() != null && !bedPresent(m)) return 0;
        var s = stock(m);
        int done = 0;
        var input=new ProcessWork.Batch();
        var output=new ProcessWork.Batch();
        var supply = supply(m);
        while (done < jobs && check(m, r, s, supply) == Catalysis.Stop.READY) {
            var carrier=supply.fluid(f -> true);
            if (!supply.spend(carrier, r.mb(), r.fe())) break;
            input.fluid(carrier,r.mb()).add(s.kind(),r.units());
            s.use(r.units());
            if (r.fluid() != null) {
                var product=fluid(r);
                int stored=Tank.put(m, PRODUCT, Catalysis.TANK, product);
                output.fluid(product,stored);
            } else {
                var product=item(r.sample()).copyWithCount(r.amount());
                s.lay(product);
                output.add(product);
            }
            done++;
        }
        if (done > 0) {
            ProcessWork.commit(m, MachinePanels.upgrades(m).stats().ticks(r.ticks()),input,output);
            MachineRecord.add(m, done);
            save(m, s);
        }
        return done;
    }

    @Override public List<MachineSettings.Def> settings() { return List.of(MachineSettings.RUN, MachineSettings.REDSTONE); }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        var supply = supply(m);
        int mb = supply.fluid(f -> true).getAmount(), fe = supply.fe();
        var s = stock(m);
        // The numerator already includes connected peers. Read the same line for both denominators.
        long volume = supply.line().stream().mapToLong(PlantStores::carrierLimit).sum();
        long energy = (long) Catalysis.POWER * supply.line().size();
        return List.of(new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BUCKET, Math.min(1f, mb / (float) Math.max(1L, volume)),
                        mb + "/" + volume, "exile_core.machine.unit.mb", KEY + "carrier"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, Math.min(1f, fe / (float) Math.max(1L, energy)),
                        fe + "/" + energy, "exile_core.machine_shop.panel.unit.fe", "exile_core.machine_shop.panel.gauge.charge"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, s.kind().isEmpty() ? Items.HOPPER : s.kind().getItem(), s.count() / 64f,
                        Integer.toString(s.count()), "", KEY + "stock"));
    }

    @Override public MachinePanel.Flow flow(FormedMachine m) {
        var r = route(m);
        if (r == null) return MachinePanel.Flow.NONE;
        var sample = held(m, SAMPLE);
        var inputs = new java.util.ArrayList<MachinePanel.Buffer>();
        inputs.add(new MachinePanel.Buffer(sample, 1f, Cue.Gauge.FILL.tint, true, sample.getHoverName()));
        if (r.catalyst() != null) {
            var catalyst = item(r.catalyst());
            boolean seated = r.catalyst().equals(id(held(m, CATALYST)));
            inputs.add(new MachinePanel.Buffer(catalyst, seated ? 1f : 0f, Cue.Gauge.FILL.tint, true, catalyst.getHoverName()));
        }
        var s = stock(m);
        var feed = feedIcon(r);
        inputs.add(new MachinePanel.Buffer(feed.copyWithCount(r.units()), Math.min(1f, s.count() / (float) r.units()),
                Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "cost", r.units(), feed.getHoverName(), r.mb(), PhysicalUnits.stored(r.fe()))));
        var output = item(r.sample()).copyWithCount(r.fluid() == null ? r.amount() : 1);
        float fill = r.fluid() == null ? (float) s.table().stream().mapToDouble(i -> (double) i.getCount() / i.getMaxStackSize()).sum() / s.slots()
                : Tank.held(m, PRODUCT).getAmount() / (float) Catalysis.TANK;
        long left = m.data().getLong(NEXT) - m.level().getGameTime();
        int forecast = MachinePanels.upgrades(m).stats().ticks(r.ticks());
        int duration = m.data().contains(NEXT) ? PanelReadings.period(m, forecast) : forecast;
        float progress = left <= 0 ? 0f : Math.max(0f, 1f - left / (float) duration);
        return new MachinePanel.Flow(inputs, progress,
                List.of(new MachinePanel.Buffer(output, fill, Cue.Gauge.FILL.tint, false, output.getHoverName())));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (OrderBook.enabled(m)) return OrderBook.state(m);
        var r = route(m);
        if (r == null) return need(m, SAMPLE, "guide", ItemStack.EMPTY);
        if (r.catalyst() != null && !bedPresent(m))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                    Component.literal("Place a Catalyst Window in front of the catalyst frame as the replaceable bed."))
                    .pointing(bedPos(m), item("exile_core:catalyst_window"));
        return switch (check(m, r, stock(m), supply(m))) {
            case SEALED -> need(m, SAMPLE, "sealed", ItemStack.EMPTY);
            case CATALYST -> need(m, CATALYST, "needs", item(r.catalyst()), item(r.catalyst()).getHoverName());
            case FEED -> need(m, FEED, "cost", feedIcon(r), r.units(), feedIcon(r).getHoverName(), r.mb(), PhysicalUnits.stored(r.fe()));
            case FULL -> need(m, OUT, "full", ItemStack.EMPTY);
            case POWER -> need(m, POWER, "power", new ItemStack(Items.REDSTONE), PhysicalUnits.stored(r.fe()));
            case LIQUID -> need(m, TANK, "fill", new ItemStack(Items.BUCKET), r.mb());
            case READY -> MachinePanel.State.of(MachinePanel.Kind.WORKING,
                    Component.translatable(KEY + "working", held(m, SAMPLE).getHoverName()));
        };
    }

    private static MachinePanel.State need(FormedMachine m, String part, String why, ItemStack icon, Object... args) {
        var at = m.layout().cellsOf(part).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
        return MachinePanel.State.of(icon.isEmpty() ? MachinePanel.Kind.BLOCKED : MachinePanel.Kind.STARVED,
                Component.translatable(KEY + why, args)).pointing(at, icon);
    }
}
