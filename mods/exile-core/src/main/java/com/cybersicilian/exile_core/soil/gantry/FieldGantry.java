package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.WorkPass;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The formed field gantry (#2353, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 6. Its verb:
 * reap and resow a fenced plot in one pass, a row at a time as the gantry rolls along it. A gantry on two girder rails
 * over a plot 5 wide and 5, 9 or 13 long ({@code exile/multiblocks/field_gantry_<length>.json}, written by
 * {@code tools/multiblocks/field_gantry.py}); along its front, the parts are:
 *
 * <ul>
 *   <li><b>Drive</b> (a kept Create shaft): rotation at {@link #MIN_RPM} or more moves the gantry; faster turns, faster
 *       rows.</li>
 *   <li><b>Bin</b> (a kept barrel): seed in, harvest out, so hoppers and funnels reach it.</li>
 *   <li><b>Head</b> (the controller): the plate, bin, drive and the row it is on; it opens the panel ({@link GantryPanel}).</li>
 * </ul>
 * Each pass works one position (more with jobs upgrades): a ripe crop is reaped by its own drops and resown at once from one
 * of its seeds (from the bin if the drops held none); picked plants (berry bushes) are picked and stay, stems give their
 * fruit, and an empty cell is sown from the bin with the first plant that will grow there ({@link GantryCrops}, #2606). The harvest goes to the bin; a bin with no empty slot stops it. It is the
 * second road beside Create's harvester, which only reaps (rule 13). Unformed, the drive and bin stand as they were.
 */
public final class FieldGantry implements FormedBehaviour, MachinePanelSource {
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem seed
                && GantryCrops.sowable(seed.getBlock().defaultBlockState());
    }


    static final int[] LENGTHS = {5, 9, 13};
    static final String HEAD = "head", DRIVE = "drive", BIN = "bin", RAIL = "rail";
    /** The slowest drive that moves the gantry. */
    static final int MIN_RPM = 16;
    /** Ticks a row at 64 RPM, before upgrades. */
    static final int BASE_TICKS = 100;
    static final int CHECK_TICKS = 10;
    static final String NEXT = "next", PERIOD = "period", ROW = "row", COLUMN = "gantry_column", HEAD_ROW = "gantry_head_row", HEAD_COLUMN = "gantry_head_column";
    static final FieldGantry INSTANCE = new FieldGantry();

    private FieldGantry() {}

    static ResourceLocation id(int length) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "field_gantry_" + length);
    }

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            for (int n : LENGTHS) {
                FormBehaviours.register(id(n), INSTANCE);
                MachineActivity.serverOnly(id(n), GantryLoad.KEY);
            }
        }
    }

    /** What one pass did. */
    record Pass(int reaped, int sown, Step step) {}

    enum Step { WORKED, IDLE_ROW, NO_DRIVE, NO_BIN, BIN_FULL }

    /** Read at rest while a player looks (cue/Tell, #2624): the rail shows how far along its row the gantry is, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!RAIL.equals(part)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, rowShare(m), new ItemStack(Items.WHEAT)));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!RAIL.equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp)
            Cue.glance(sp, hit.getBlockPos(), Cue.Gauge.PROGRESS, rowShare(m), new ItemStack(Items.WHEAT));
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) {
            // Rehydrate only standing stock after a load. Never restart the cut.
            if (GantryLoad.pending(m) && MachineActivity.state(m.data()).isEmpty()) {
                new GantryPass(m, speed(m)).publish(MachineSettings.running(m) ? "blocked" : "held");
                m.changed();
            }
            return;
        }
        float rpm = speed(m);
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = Math.max(1, rowTicks(rpm, ups) / 5);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) pass(m, level, rpm, ups.jobs());
        else {
            new GantryPass(m, rpm).publish("held");
            m.changed();
        }
    }

    static int rowTicks(float rpm, UpgradeStats ups) {
        return ups.ticks(Math.max(10, Math.round(BASE_TICKS * 64f / Math.max(MIN_RPM, Math.abs(rpm)))));
    }

    /** Moves the head over {@code positions} cells (one at least), reaping and resowing each. */
    static Pass pass(FormedMachine m, ServerLevel level, float rpm, int positions) {
        var motion = new GantryPass(m, rpm);
        if (!Float.isFinite(rpm) || Math.abs(rpm) < MIN_RPM)
            return stopped(m, motion, "no_drive", Step.NO_DRIVE);
        IItemHandler bin = bin(m, level);
        if (bin == null) return stopped(m, motion, "no_bin", Step.NO_BIN);
        var travel = new WorkPass(m);
        var carry = new GantryLoad(m);
        if (GantryLoad.pending(m)) {
            int received = carry.deliver(bin, travel);
            if (received > 0) travel.finish(m.data().getInt(PERIOD));
            return stopped(m, motion, GantryLoad.pending(m) ? "blocked" : "delivered",
                    received > 0 ? Step.WORKED : Step.BIN_FULL);
        }
        List<List<BlockPos>> plot = rows(m);
        if (plot.isEmpty()) return stopped(m, motion, "idle", Step.IDLE_ROW);
        var crops = new GantryCrops(carry);
        int reaped = 0, sown = 0;
        boolean full = false;
        // Each step addresses one physical cell. Persist both the next cursor and
        // the last head position so reloads and blocked output resume in place.
        for (int i = 0; i < Math.max(1, positions) && !full; i++) {
            int row = Math.floorMod(m.data().getInt(ROW), plot.size());
            List<BlockPos> cells = plot.get(row);
            if (cells.isEmpty()) break;
            int column = Math.floorMod(m.data().getInt(COLUMN), cells.size());
            BlockPos p = cells.get(column);
            m.data().putInt(HEAD_ROW, row);
            m.data().putInt(HEAD_COLUMN, column);
            if (!level.hasChunkAt(p)) break;
            var target = GantryPass.crop(p, level.getBlockState(p));
            boolean fruit = !p.equals(target);
            if (fruit && !level.hasChunkAt(target)) break;
            if (!fruit || plot.stream().anyMatch(bed -> bed.contains(target))) {
                var before = level.getBlockState(target);
                if (!before.isAir() && !hasRoom(bin)) { full = true; break; }
                var tray = travel.new Tray(p, bin);
                if (crops.harvest(level, p, tray)) {
                    tray.accept();
                    reaped++;
                    motion.action(row, target, before, level.getBlockState(target), fruit);
                } else if (!GantryLoad.pending(m) && !fruit && before.isAir() && crops.plant(level, p, tray)) {
                    tray.accept();
                    sown++;
                    motion.action(row, p, before, level.getBlockState(p), false);
                }
                if (GantryLoad.pending(m)) { full = true; break; }
            }
            column++;
            if (column == cells.size()) {
                column = 0;
                m.data().putInt(ROW, (row + 1) % plot.size());
            }
            m.data().putInt(COLUMN, column);
        }
        if (reaped + sown > 0) {
            travel.finish(m.data().getInt(PERIOD));
            MachineRecord.add(m, reaped + sown);
            level.playSound(null, m.controllerPos(), SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.6f, 0.9f);
        }
        motion.publish(full ? "blocked" : reaped + sown > 0 ? "worked" : "idle");
        m.changed();
        Step step = reaped + sown > 0 ? Step.WORKED : full ? Step.BIN_FULL : Step.IDLE_ROW;
        return new Pass(reaped, sown, step);
    }

    private static Pass stopped(FormedMachine m, GantryPass motion, String status, Step step) {
        motion.publish(status);
        m.changed();
        return new Pass(0, 0, step);
    }

    @Override
    public void unforming(FormedMachine m) {
        if (m.level() instanceof ServerLevel) new GantryLoad(m).release();
    }

    /** The plot's crop cells (the top interior layer) in rows across its long side, nearest the head first. */
    static List<List<BlockPos>> rows(FormedMachine m) {
        List<MultiblockPattern.Cell> inside = m.layout().interior();
        if (inside.isEmpty()) return List.of();
        int top = inside.stream().mapToInt(MultiblockPattern.Cell::dy).max().orElse(0);
        List<MultiblockPattern.Cell> crops = inside.stream().filter(c -> c.dy() == top).toList();
        int spanX = span(crops, true), spanZ = span(crops, false);
        boolean alongZ = spanZ >= spanX;
        TreeMap<Integer, List<BlockPos>> byRow = new TreeMap<>(Comparator.<Integer>comparingInt(i -> Math.abs(i)).thenComparingInt(i -> i));
        for (MultiblockPattern.Cell c : crops) {
            int key = alongZ ? c.dz() : c.dx();
            byRow.computeIfAbsent(key, k -> new ArrayList<>()).add(m.controllerPos().offset(c.dx(), c.dy(), c.dz()));
        }
        return new ArrayList<>(byRow.values());
    }

    private static int span(List<MultiblockPattern.Cell> cells, boolean x) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (MultiblockPattern.Cell c : cells) {
            int v = x ? c.dx() : c.dz();
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        return hi - lo;
    }

    /** How far along the plot the gantry stands, 0 to 1. */
    static float rowShare(FormedMachine m) {
        int n = rows(m).size();
        return n <= 1 ? 0f : Math.floorMod(m.data().getInt(HEAD_ROW), n) / (float) (n - 1);
    }

    static float speed(FormedMachine m) {
        return cell(m, DRIVE).map(p -> KineticSpeed.at(m.level(), p)).orElse(0f);
    }

    /** Whether the bin has an empty slot for a cell's harvest. */
    static boolean hasRoom(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler bin(FormedMachine m, Level level) {
        return cell(m, BIN).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + BASE_TICKS);
        m.data().putInt(PERIOD, BASE_TICKS);
        m.data().putInt(ROW, 0);
        m.data().putInt(COLUMN, 0);
        m.data().putInt(HEAD_ROW, 0);
        m.data().putInt(HEAD_COLUMN, 0);
    }

    // ---- Panel and plate (GantryPanel) --------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return GantryPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return GantryPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return GantryPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return GantryPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // the gantry works the plot itself

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return GantryPanel.act(m, player, action);
    }
}
