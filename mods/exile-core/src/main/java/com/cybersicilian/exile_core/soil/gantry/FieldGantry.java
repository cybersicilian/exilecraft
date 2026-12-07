package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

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
 * Each pass works one row (more with jobs upgrades): a ripe crop ({@link CropBlock#isMaxAge}) is reaped by its own drops
 * and resown at once from one of its seeds (from the bin if the drops held none); bare farmland is sown from the bin
 * with the first seed that will grow there. The harvest goes to the bin; a bin with no empty slot stops it. It is the
 * second road beside Create's harvester, which only reaps (rule 13). Unformed, the drive and bin stand as they were.
 */
public final class FieldGantry implements FormedBehaviour, MachinePanelSource {
    static final int[] LENGTHS = {5, 9, 13};
    static final String HEAD = "head", DRIVE = "drive", BIN = "bin", RAIL = "rail";
    /** The slowest drive that moves the gantry. */
    static final int MIN_RPM = 16;
    /** Ticks a row at 64 RPM, before upgrades. */
    static final int BASE_TICKS = 100;
    static final int CHECK_TICKS = 10;
    static final String NEXT = "next", PERIOD = "period", ROW = "row";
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
            for (int n : LENGTHS) FormBehaviours.register(id(n), INSTANCE);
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
        if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) != 0 || now < m.data().getLong(NEXT)) return;
        float rpm = speed(m);
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = rowTicks(rpm, ups);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) pass(m, level, rpm, ups.jobs());
        m.changed();
    }

    static int rowTicks(float rpm, UpgradeStats ups) {
        return ups.ticks(Math.max(10, Math.round(BASE_TICKS * 64f / Math.max(MIN_RPM, Math.abs(rpm)))));
    }

    /** Rolls the gantry over {@code rows} rows (one at least), reaping and resowing each; the row it ends on is kept. */
    static Pass pass(FormedMachine m, ServerLevel level, float rpm, int rows) {
        if (Math.abs(rpm) < MIN_RPM) return new Pass(0, 0, Step.NO_DRIVE);
        IItemHandler bin = bin(m, level);
        if (bin == null) return new Pass(0, 0, Step.NO_BIN);
        List<List<BlockPos>> plot = rows(m);
        if (plot.isEmpty()) return new Pass(0, 0, Step.IDLE_ROW);
        int reaped = 0, sown = 0;
        boolean full = false;
        for (int i = 0; i < Math.max(1, rows) && !full; i++) {
            int row = Math.floorMod(m.data().getInt(ROW), plot.size());
            for (BlockPos p : plot.get(row)) {
                if (!hasRoom(bin)) { full = true; break; }
                if (reap(level, p, bin)) reaped++;
                else if (sow(level, p, bin)) sown++;
            }
            if (!full) m.data().putInt(ROW, (row + 1) % plot.size());
        }
        if (reaped + sown > 0) {
            MachineRecord.add(m, reaped + sown);
            level.playSound(null, m.controllerPos(), SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.6f, 0.9f);
        }
        m.changed();
        Step step = reaped + sown > 0 ? Step.WORKED : full ? Step.BIN_FULL : Step.IDLE_ROW;
        return new Pass(reaped, sown, step);
    }

    /** Reaps a ripe crop at {@code p} by its own drops and resows it with one of its seeds; false when nothing was ripe. */
    private static boolean reap(ServerLevel level, BlockPos p, IItemHandler bin) {
        BlockState state = level.getBlockState(p);
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) return false;
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, level, p, null));
        boolean seeded = false;
        for (ItemStack d : drops) {
            if (d.is(crop.asItem()) && !d.isEmpty()) { d.shrink(1); seeded = true; break; }
        }
        if (!seeded) {
            int slot = find(bin, crop.asItem());
            seeded = slot >= 0 && !bin.extractItem(slot, 1, false).isEmpty();
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p, Block.getId(state));
        level.setBlockAndUpdate(p, seeded ? crop.getStateForAge(0) : Blocks.AIR.defaultBlockState());
        for (ItemStack d : drops) {
            if (d.isEmpty()) continue;
            ItemStack left = ItemHandlerHelper.insertItemStacked(bin, d, false);
            if (!left.isEmpty()) Block.popResource(level, p, left);
        }
        return true;
    }

    /** Sows bare, tilled soil at {@code p} with the first seed in the bin that will grow there. */
    private static boolean sow(ServerLevel level, BlockPos p, IItemHandler bin) {
        if (!level.getBlockState(p).isAir() || !(level.getBlockState(p.below()).getBlock() instanceof FarmBlock)) return false;
        for (int i = 0; i < bin.getSlots(); i++) {
            ItemStack s = bin.getStackInSlot(i);
            if (!(s.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof CropBlock)) continue;
            BlockState plant = bi.getBlock().defaultBlockState();
            if (!plant.canSurvive(level, p)) continue;
            if (bin.extractItem(i, 1, false).isEmpty()) continue;
            level.setBlockAndUpdate(p, plant);
            return true;
        }
        return false;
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
        return n <= 1 ? 0f : Math.floorMod(m.data().getInt(ROW), n) / (float) (n - 1);
    }

    static float speed(FormedMachine m) {
        return cell(m, DRIVE).map(p -> KineticSpeed.at(m.level(), p)).orElse(0f);
    }

    private static int find(IItemHandler h, Item item) {
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) return i;
        return -1;
    }

    /** Whether the bin has an empty slot for a row's harvest. */
    static boolean hasRoom(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler bin(FormedMachine m, Level level) {
        return cell(m, BIN).map(p -> level.getCapability(Capabilities.ItemHandler.BLOCK, p, null)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + BASE_TICKS);
        m.data().putInt(PERIOD, BASE_TICKS);
        m.data().putInt(ROW, 0);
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
