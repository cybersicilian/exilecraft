package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.work.CutPlan;
import com.cybersicilian.exile.rules.work.Lumber;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.SawStations;
import com.cybersicilian.exile_core.multiblock.form.ServiceReserve;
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
 * The formed lumber mill (#2332; docs/progression/processing-ladders.md, wood): the wood ladder's factory rung, Act 4,
 * on electricity. Its verb is planning the cut, which Create's saw (one recipe a pass) does not have: each log on the
 * deck is debarked and cut to the {@link CutPlan} set on the panel, planks, slabs, sticks or beams in one pass with
 * sawdust and bark besides, the offcuts graded down to sticks ({@link Milling}, #2682), and every product lands on the
 * sorting table, stacked by species. Built in a row on a timber frame
 * ({@code exile/multiblocks/lumber_factory.json}): a log deck of two sawhorses, the gang saw (the controller), two
 * tables, and a copper power block behind the saw that takes FE from any wire ({@link FormedEnergyFaces}).
 *
 * <ul>
 *   <li><b>Deck</b>: logs load on it, one species in manual mode or mixed for orders, up to {@link #DECK_LOGS} (times capacity upgrades).</li>
 *   <li><b>Saw</b> (the controller): an empty hand reads the charge.</li>
 *   <li><b>Tables</b>: an empty hand takes what is cut.</li>
 *   <li><b>Plate</b>: deck, tables and charge; opens the panel ({@link MillPanel}), whose Plan setting picks the cut.</li>
 * </ul>
 * Each cut saws up to {@link #BATCH} logs on the primary blade every {@link #BASE_TICKS} (shortened by speed upgrades),
 * spending {@link #FE_PER_LOG} each (times the upgrades' fuel factor), and only when the tables take all a log gives.
 * Funnels reach the deck and the tables ({@link MillItems}). Unformed, the deck and the tables drop.
 */
public final class LumberMill implements FormedBehaviour, MachinePanelSource, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "lumber_factory");
    static final String DECK = "deck", SAW = "saw", TABLES = "tables", POWER = "power";
    static final String STOCK = "mill", CHARGE = "charge", NEXT = "next", PERIOD = "period";
    /** Logs the deck holds before upgrades: {@link Lumber#LUMBER_MILL}'s batch. */
    static final int DECK_LOGS = Lumber.LUMBER_MILL.batch();
    static final int TABLE_SLOTS = 12;
    static final int BASE_TICKS = 100;
    static final int BATCH = 4;
    static final int CHECK_TICKS = 10;
    /** FE a log costs: the debarker and the gang saw together. */
    static final int FE_PER_LOG = 400;
    static final int CAPACITY = 40 * FE_PER_LOG;
    static final int MAX_IN = 2 * FE_PER_LOG;
    static final LumberMill INSTANCE = new LumberMill();

    private LumberMill() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            MillItems.register();
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER.equals(part) ? new FormedEnergyFaces.Charge(m, CHARGE, CAPACITY, MAX_IN) : null);
        }
    }

    static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, TABLE_SLOTS, m.level().registryAccess()).mixed(OrderBook.enabled(m));
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m, STOCK, DECK, TABLES);
        ProcessFeed.stock(m, s.total());
        m.changed();
    }

    static int capacity(FormedMachine m) {
        return com.cybersicilian.exile_core.multiblock.form.RackBanks.energyLimit(m,CAPACITY);
    }

    static int charge(FormedMachine m) { return FormedEnergyFaces.Charge.stored(m, CHARGE); }

    // Speed already changes the interval. Only apply the per-job fuel factor here.
    /** FE one log costs under the machine's upgrades. */
    static int feFor(FormedMachine m) {
        return (int) Math.ceil(FE_PER_LOG * MachinePanels.upgrades(m).stats().fuel());
    }

    static int deckCap(FormedMachine m) { return MachinePanels.upgrades(m).stats().scaled(DECK_LOGS); }

    /** Read at rest while a player looks: the saw shows its charge, tables with timber ask to be cleared. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (SAW.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, charge(m) / (double) capacity(m), new ItemStack(Items.REDSTONE)));
        if (!TABLES.equals(part)) return null;
        List<ItemStack> table = stock(m).table();
        return table.isEmpty() ? null : Tell.Reading.of(null, new Step.Take(table.get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean deck = DECK.equals(part);
        if (!deck && !(stack.isEmpty() && (SAW.equals(part) || TABLES.equals(part)))) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (deck && stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (SAW.equals(part)) {
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, charge(m) / (double) capacity(m), new ItemStack(Items.REDSTONE));
            return ItemInteractionResult.CONSUME;
        }
        FormedStock s = stock(m);
        if (TABLES.equals(part)) {
            List<ItemStack> lifted = s.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack i : lifted) if (!player.getInventory().add(i)) player.drop(i, false);
            save(m, s);
            return ItemInteractionResult.CONSUME;
        }
        if (load(m, level, s, stack) == 0 && sp != null) {
            if (!Sawing.saws(level, stack)) Cue.no(sp, at, Why.WRONG_TOOL);
            else if (!s.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, s.kind().copyWithCount(1));   // the deck holds another species
            else Cue.no(sp, at, Why.FULL);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Loads logs from {@code stack} on the deck; how many went on. */
    static int load(FormedMachine m, ServerLevel level, FormedStock s, ItemStack stack) {
        if (!Sawing.saws(level, stack)) return 0;
        int moved = s.load(stack, deckCap(m));
        if (moved == 0) return 0;
        save(m, s);
        level.playSound(null, m.controllerPos(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return moved;
    }

    @Override
    public boolean ticks() { return true; }

    @Override public QueuedProcessor.Line production(FormedMachine m) {
        var level = (ServerLevel) m.level();
        var s = stock(m);
        int fe = feFor(m);
        return new StockLine(m, s, "logs", MillPanel.PLAN, BATCH, m.data().getInt(PERIOD), CHARGE, null,
                input -> Sawing.saws(level, input),
                (input, plan, n) -> {
                    var products = new ArrayList<ItemStack>();
                    for (var part : Milling.cut(level, input, CutPlan.of(plan))) {
                        int remaining = part.getCount() * n;
                        while (remaining > 0) {
                            int count = Math.min(remaining, part.getMaxStackSize());
                            products.add(part.copyWithCount(count));
                            remaining -= count;
                        }
                    }
                    return new StockLine.Cost(n, products, n * fe, 0);
                }, n -> {
                    MachineRecord.add(m, n);
                    save(m, s);
                    level.playSound(null, m.controllerPos(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8f, 0.7f);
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
        else if (MachineSettings.running(m)) {
            int jobs=PanelControl.jobs(m,ups.jobs());
            cut(m,level,jobs);
            SawStations.schedule(m,jobs);
        }
        m.changed();
    }

    /**
     * One cut: one base batch (legacy installations retain their extra lanes) from the deck, each cut to the plan set, while the charge pays
     * for it and the tables take all it gives. Returns how many logs were cut. GameTests call it directly.
     */
    static int cut(FormedMachine m, ServerLevel level, int jobs) {
        FormedStock s = stock(m);
        CutPlan plan = MillPanel.plan(m);
        int fe = feFor(m);
        var timber = new ProcessWork.Batch();
        var products = new ProcessWork.Batch();
        int n = 0;
        // Framed extra tools process separately from the original arbor.
        int base=PanelControl.modular(m)?1:Math.max(1,jobs);
        while (n < base * BATCH && s.count() > 0) {
            List<ItemStack> made = Milling.cut(level, s.kind(), plan);
            if (made.isEmpty() || !s.fits(made) || !FormedEnergyFaces.Charge.spend(m, CHARGE, fe)) break;
            for (ItemStack p : made) s.lay(p.copy());
            timber.add(s.kind());
            products.addAll(made);
            s.use(1);
            n++;
        }
        if (n == 0) return 0;
        ProcessWork.commit(m, m.data().getInt(PERIOD), timber, products);
        MachineRecord.add(m, n);
        save(m, s);
        level.playSound(null, m.controllerPos(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8f, 0.7f);
        level.playSound(null, m.controllerPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4f, 0.8f);
        return n;
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(TABLE_SLOTS));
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
        for (ItemStack i : drop) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, i);
        m.data().remove(STOCK);
        ServiceReserve.recover(m,CHARGE);
    }

    // ---- Panel and plate (MillPanel) -----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return MillPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return OrderBook.enabled(m) ? OrderBook.state(m) : MillPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return MillPanel.flow(m); }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine m) { return MillPanel.recipe(m); }

    @Override
    public List<MachineSettings.Def> settings() { return MillPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // powered, not worked by hands

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return MillPanel.act(m, player, action, arg, value);
    }
}
