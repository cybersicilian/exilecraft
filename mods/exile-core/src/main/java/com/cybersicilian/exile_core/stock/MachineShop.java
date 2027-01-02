package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.work.PartsPlan;
import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.StockLine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessFeed;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.work.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed machine shop (#2337; docs/progression/processing-ladders.md, metal stock): the stock ladder's factory
 * rung, Act 4, on electricity. Its verb is planning the parts, which the press and the rolling mill (one recipe a pass)
 * do not have: each pass of bar stock on the rack is cut to the {@link PartsPlan} set on the panel, plates, rods, wire
 * or screws, or a kit of all four in one pass ({@link Machining}), and every part lands in the parts bins. Built in a
 * row on a stone frame ({@code exile/multiblocks/machine_shop.json}): a bar rack of two bench vises, the crank drawing
 * bench as the lathe (the controller), two bins, and a copper power block behind the lathe that takes FE from any wire
 * ({@link FormedEnergyFaces}).
 *
 * <ul>
 *   <li><b>Rack</b>: ingots load on it, one metal in manual mode or mixed for orders, up to {@link #RACK_PIECES} (times capacity upgrades).</li>
 *   <li><b>Lathe</b> (the controller): an empty hand reads the charge.</li>
 *   <li><b>Bins</b>: an empty hand takes what is cut.</li>
 *   <li><b>Plate</b>: rack, bins and charge; opens the panel ({@link ShopPanel}), whose Plan setting picks the bill.</li>
 * </ul>
 * Each pass cuts up to {@link #BATCH} pieces (times jobs upgrades) every {@link #BASE_TICKS} (shortened by speed
 * upgrades), spending {@link #FE_PER_PIECE} each (times the upgrades' fuel factor), and only when the bins take all the pass
 * gives. Funnels reach the rack and the bins ({@link ShopItems}). Unformed, the rack and the bins drop.
 * <p>
 * <b>Laser grade</b> (Act 7): with a laser on the lathe, it cuts with a beam, which needs no bar to grip: the rack takes
 * plates and metal rods as well as ingots, a plate cut to wire and a rod to screws.
 */
public final class MachineShop implements FormedBehaviour, MachinePanelSource, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machine_shop");
    static final String RACK = "rack", LATHE = "lathe", BINS = "bins", POWER = "power";
    static final String STOCK = "shop", CHARGE = "charge", NEXT = "next", PERIOD = "period", TOOL = "shop_tool";
    /** Pieces the rack holds before upgrades: {@link Stock#MACHINE_SHOP}'s batch. */
    static final int RACK_PIECES = Stock.MACHINE_SHOP.batch();
    static final int BIN_SLOTS = 12;
    static final int BASE_TICKS = 100;
    /** Pieces a pass cuts before jobs upgrades: two of each part on the kit plan. */
    static final int BATCH = 8;
    static final int CHECK_TICKS = 10;
    /** FE a piece costs: the rolls, the lathe and the cutters together. */
    static final int FE_PER_PIECE = 600;
    static final int CAPACITY = 40 * FE_PER_PIECE;
    static final int MAX_IN = 2 * FE_PER_PIECE;
    static final MachineShop INSTANCE = new MachineShop();

    private MachineShop() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            ShopItems.register();
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER.equals(part) ? new FormedEnergyFaces.Charge(m, CHARGE, CAPACITY, MAX_IN) : null);
        }
    }

    static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, BIN_SLOTS, m.level().registryAccess()).mixed(OrderBook.enabled(m));
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, RACK, BINS);
        ProcessFeed.stock(m, s.total());
        m.changed();
    }

    static int capacity(FormedMachine m) {
        return com.cybersicilian.exile_core.multiblock.form.RackBanks.energyLimit(m,CAPACITY);
    }

    static int charge(FormedMachine m) { return FormedEnergyFaces.Charge.stored(m, CHARGE); }

    // Speed already changes the interval. Only apply the per-job fuel factor here.
    /** FE one piece costs under the machine's upgrades. */
    static int feFor(FormedMachine m) {
        return (int) Math.ceil(FE_PER_PIECE * MachinePanels.upgrades(m).stats().fuel());
    }

    /** A paid, removable tool specializes one plan. An empty toolpost retains legacy operation. */
    static PartsPlan toolPlan(ItemStack tool) {
        if (tool.is(Items.IRON_AXE)) return PartsPlan.PLATES;
        if (tool.is(Items.IRON_PICKAXE)) return PartsPlan.RODS;
        if (tool.is(Items.SHEARS)) return PartsPlan.WIRE;
        if (tool.is(Items.IRON_SWORD)) return PartsPlan.SCREWS;
        return null;
    }

    static ItemStack tool(FormedMachine m) {
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(TOOL));
    }

    static boolean toolAllows(FormedMachine m, PartsPlan plan) {
        ItemStack installed = tool(m);
        return installed.isEmpty() || toolPlan(installed) == plan;
    }

    static int toolFeFor(FormedMachine m, PartsPlan plan) {
        int base = feFor(m);
        return tool(m).isEmpty() ? base : Math.max(1, (int) Math.ceil(base * 0.75));
    }

    static int rackCap(FormedMachine m) { return MachinePanels.upgrades(m).stats().scaled(RACK_PIECES); }

    /** Only the mounted specialist fitting changes accepted stock. */
    public static boolean laserGrade(FormedMachine m) {
        return Fittings.fitted(m, "laser").isPresent();
    }

    /** Read at rest while a player looks: the lathe shows its charge, bins with parts ask to be cleared. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (LATHE.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, charge(m) / (double) capacity(m), new ItemStack(Items.REDSTONE)));
        if (!BINS.equals(part)) return null;
        List<ItemStack> bins = stock(m).table();
        return bins.isEmpty() ? null : Tell.Reading.of(null, new Step.Take(bins.get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean rack = RACK.equals(part);
        if (LATHE.equals(part) && (toolPlan(stack) != null || (stack.isEmpty() && player.isShiftKeyDown()))) {
            if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
            ItemStack old = tool(m);
            if (stack.isEmpty() && old.isEmpty()) return ItemInteractionResult.CONSUME;
            m.data().remove(TOOL);
            if (!stack.isEmpty()) {
                ItemStack installed = stack.copyWithCount(1);
                m.data().put(TOOL, installed.save(m.level().registryAccess()));
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
            m.changed();
            return ItemInteractionResult.CONSUME;
        }
        if (!rack && !(stack.isEmpty() && (LATHE.equals(part) || BINS.equals(part)))) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (rack && stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (LATHE.equals(part)) {
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, charge(m) / (double) capacity(m), new ItemStack(Items.REDSTONE));
            return ItemInteractionResult.CONSUME;
        }
        FormedStock s = stock(m);
        if (BINS.equals(part)) {
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack i : lifted) if (!player.getInventory().add(i)) player.drop(i, false);
            save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        boolean laser = laserGrade(m);
        if (load(m, level, s, stack, laser) == 0 && sp != null) {
            if (!laser && Machining.machines(level, stack, true)) {
                var need = Fittings.required(m, "laser", "exile_core.machine_shop.panel.why.laser");
                if (need.at() != null) Cue.want(sp, need.at(), need.wanted());
                else Cue.no(sp, at, Why.WRONG_TOOL);
            } else if (!Machining.machines(level, stack, laser)) Cue.no(sp, at, Why.WRONG_TOOL, MetalStock.ingotSample());
            else if (!s.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, s.kind().copyWithCount(1));   // the rack holds another metal
            else Cue.no(sp, at, Why.FULL);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Loads bar stock from {@code stack} on the rack; how many pieces went on. */
    static int load(FormedMachine m, ServerLevel level, FormedStock s, ItemStack stack, boolean laser) {
        if (!Machining.machines(level, stack, laser)) return 0;
        int moved = s.load(stack, rackCap(m));
        if (moved == 0) return 0;
        save(m, s);
        level.playSound(null, m.controllerPos(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return moved;
    }

    @Override
    public boolean ticks() { return true; }

    @Override public QueuedProcessor.Line production(FormedMachine m) {
        var level = (ServerLevel) m.level();
        var s = stock(m);
        boolean laser = laserGrade(m);
        return new StockLine(m, s, "pieces", ShopPanel.PLAN, BATCH, m.data().getInt(PERIOD), CHARGE, null,
                input -> Machining.machines(level, input, laser),
                (input, plan, n) -> {
                    PartsPlan selected = PartsPlan.of(plan);
                    if (!toolAllows(m, selected)) return null;
                    return new StockLine.Cost(n, Machining.parts(level, input, selected, n, laser),
                            n * toolFeFor(m, selected), 0);
                },
                n -> {
                    MachineRecord.add(m, n);
                    save(m, s);
                    level.playSound(null, m.controllerPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6f, 1.3f);
                });
    }

    @Override public int maxPanelLanes() { return 8; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(BASE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (OrderBook.enabled(m)) OrderBook.run(m);
        else if (MachineSettings.running(m)) cut(m, level, PanelControl.jobs(m, ups.jobs()), laserGrade(m));
        m.changed();
    }

    /** How many pieces the next pass takes: what the rack holds, up to {@code jobs} x {@link #BATCH}, that the charge pays for. */
    static int pass(FormedMachine m, FormedStock s, int jobs, boolean laser) {
        if (!toolAllows(m, ShopPanel.plan(m))) return 0;
        int fe = toolFeFor(m, ShopPanel.plan(m));
        int pieces = Math.min(Math.min(s.count(), Math.max(1, jobs) * BATCH), charge(m) / fe);
        // Release whole extra lanes first. A single funded pass still commits atomically.
        if (m.level() instanceof ServerLevel level) {
            while (pieces > BATCH && !s.fits(Machining.parts(level, s.kind(), ShopPanel.plan(m), pieces, laser)))
                pieces = ((pieces - 1) / BATCH) * BATCH;
        }
        return pieces;
    }

    /**
     * One pass: up to {@code jobs} x {@link #BATCH} pieces off the rack, shared among the parts of the plan set, while
     * the charge pays for them and the bins take all the pass gives. At the laser grade or not ({@code laser},
     * {@link #laserGrade}; GameTests pass their own, as upgrades have their own tests). Returns how many pieces were
     * cut. GameTests call it directly.
     */
    static int cut(FormedMachine m, ServerLevel level, int jobs, boolean laser) {
        FormedStock s = stock(m);
        int n = pass(m, s, jobs, laser);
        if (n <= 0) return 0;
        List<ItemStack> made = Machining.parts(level, s.kind(), ShopPanel.plan(m), n, laser);
        if (made.isEmpty() || !s.fits(made) || !FormedEnergyFaces.Charge.spend(m, CHARGE, n * toolFeFor(m, ShopPanel.plan(m)))) return 0;
        for (ItemStack p : made) s.lay(p.copy());
        var stock = s.kind();
        s.use(n);
        ProcessWork.commit(m, m.data().getInt(PERIOD), new ProcessWork.Batch().add(stock,n), new ProcessWork.Batch().addAll(made));
        MachineRecord.add(m, n);
        save(m, s);
        level.playSound(null, m.controllerPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6f, 1.3f);
        level.playSound(null, m.controllerPos(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.2f, 1.6f);
        return n;
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(BIN_SLOTS));
        m.data().putLong(NEXT, m.level().getGameTime() + BASE_TICKS);
        m.data().putInt(PERIOD, BASE_TICKS);
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        FormedStock s = stock(m);
        BlockPos at = m.controllerPos();
        List<ItemStack> drop = new ArrayList<>(s.clearBed());
        drop.addAll(s.lift(-1));
        ItemStack installed = tool(m);
        if (!installed.isEmpty()) drop.add(installed);
        m.data().remove(TOOL);
        for (ItemStack i : drop) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, i);
        m.data().remove(STOCK);
        m.data().remove(CHARGE);
    }

    // ---- Panel and plate (ShopPanel) -----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return ShopPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return OrderBook.enabled(m) ? OrderBook.state(m) : ShopPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return ShopPanel.flow(m); }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine m) { return ShopPanel.recipe(m); }

    @Override
    public List<MachineSettings.Def> settings() { return ShopPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // powered, not worked by hands

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return ShopPanel.act(m, player, action, arg, value);
    }
}
