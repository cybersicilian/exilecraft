package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessFeed;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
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
 * The formed stoneworks yard (#2358, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 4, the Mill
 * era. Its verb: dress rubble into building stone (bricks, polished or tiles) in bulk for towns and roads. A crusher
 * bed, a mechanical saw and two mason tables in a row on a casing frame, driven by Create rotation through a kept shaft
 * behind the saw ({@code exile/multiblocks/stoneworks_yard.json}). What it cuts is {@link StoneDressing}'s: the mason
 * table's own stonecutting recipes, so the masonry table stays the hand route and Create milling stays.
 *
 * <ul>
 *   <li><b>Bed</b>: a stack of rubble or stone is loaded on it. A block the yard can't dress as it is set knocks with
 *       {@link Why#CHOOSE} when another form would take it, else {@link Why#WRONG_TOOL}.</li>
 *   <li><b>Saw</b> (the controller): an empty hand reads the drive's speed.</li>
 *   <li><b>Tables</b>: an empty hand takes the dressed stone.</li>
 *   <li><b>Plate</b> (the frame in front of the saw): bed, tables and drive; it opens the panel ({@link YardPanel}),
 *       whose Form setting picks bricks, polished or tiles.</li>
 * </ul>
 * With the drive at {@link #MIN_RPM} or more, each cut dresses {@link #BATCH} blocks (times the jobs upgrades give)
 * every {@link #cutTicks} ticks: faster with the drive and speed upgrades. While it has work the drive carries
 * {@link #STRESS} su per RPM ({@link FormedStress}). Funnels and chutes reach the bed and the tables ({@link YardItems}).
 * Unformed, the bed and the tables drop.
 */
public final class StoneYard implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stoneworks_yard");
    static final String BED = "bed", SAW = "saw", TABLES = "tables", DRIVE = "drive";
    /** Slowest drive that turns the saw. */
    static final float MIN_RPM = 16f;
    /** Ticks a cut takes at 64 RPM, before upgrades. */
    static final int BASE_TICKS = 160;
    /** Blocks one cut dresses, before jobs upgrades. */
    static final int BATCH = 4;
    static final int CHECK_TICKS = 10;
    /** Create stress the yard draws through its drive while it has work, units per RPM: a saw's and a crusher's (#2600). */
    static final float STRESS = 8f;
    static final String NEXT = "next", PERIOD = "period";
    static final StoneYard INSTANCE = new StoneYard();

    private StoneYard() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            YardItems.register();   // funnels on the bed and the tables (#2600)
        }
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the saw shows its speed and tables with dressed stone ask to be cleared, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (SAW.equals(part)) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Math.min(1.0, speed(m) / 256.0), new ItemStack(Items.STONE_BRICKS)));
        if (!TABLES.equals(part) || !(m.level() instanceof ServerLevel level)) return null;
        List<ItemStack> tables = YardStore.read(m.data(), level.registryAccess()).tables();
        return tables.isEmpty() ? null : Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Take(tables.get(0).copy()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean bed = BED.equals(part);
        if (!bed && !(stack.isEmpty() && (SAW.equals(part) || TABLES.equals(part)))) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (bed && stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (SAW.equals(part)) {
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.PROGRESS, Math.min(1.0, speed(m) / 256.0), new ItemStack(Items.STONE_BRICKS));
            return ItemInteractionResult.CONSUME;
        }
        YardStore y = YardStore.read(m.data(), level.registryAccess());
        if (TABLES.equals(part)) {
            List<ItemStack> lifted = y.lift(-1);
            if (lifted.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            for (ItemStack s : lifted) if (!player.getInventory().add(s)) player.drop(s, false);
            save(m, level, y);
            return ItemInteractionResult.CONSUME;
        }
        if (load(m, level, y, stack) == 0 && sp != null) {
            StoneDressing.Form form = YardPanel.form(m);
            if (StoneDressing.product(level, ID, stack, form).isEmpty())   // set to another form, or no stone at all
                Cue.no(sp, at, StoneDressing.otherForm(level, ID, stack, form).isPresent() ? Why.CHOOSE : Why.WRONG_TOOL);
            else if (!y.bedTakes(stack)) Cue.no(sp, at, Why.WRONG_TOOL, y.kind().copyWithCount(1));   // the bed holds another stone
            else Cue.no(sp, at, Why.FULL);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Loads {@code stack} on the bed if the yard can dress it as set; how many went on. */
    static int load(FormedMachine m, ServerLevel level, YardStore y, ItemStack stack) {
        if (StoneDressing.product(level, ID, stack, YardPanel.form(m)).isEmpty()) return 0;
        int moved = y.load(stack, bedCap(m));
        if (moved == 0) return 0;
        save(m, level, y);
        level.playSound(null, m.controllerPos(), SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return moved;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        float rpm = speed(m);
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = cutTicks(rpm, ups);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) cut(m, level, rpm, ups.jobs());
        stress(m, level);
        m.changed();
    }

    /**
     * The drive carries the yard's stress while it has work (running, rubble on the bed, room on the tables), whatever
     * its speed, so an overstressed drive stays stalled until it gets more power, rather than flickering (#2600).
     */
    static void stress(FormedMachine m, ServerLevel level) {
        Optional<BlockPos> drive = m.layout().cellsOf(DRIVE).stream().findFirst().map(m::worldPos);
        if (drive.isEmpty()) return;
        YardStore y = YardStore.read(m.data(), level.registryAccess());
        ItemStack product = y.count() == 0 ? ItemStack.EMPTY : StoneDressing.product(level, ID, y.kind(), YardPanel.form(m));
        boolean work = MachineSettings.running(m) && !product.isEmpty() && y.room(product) > 0;
        FormedStress.set(level, drive.get(), work ? STRESS : 0f);
    }

    /** Ticks a cut takes at {@code rpm}: {@link #BASE_TICKS} at 64 RPM, halved at 128, under the speed upgrades. */
    static int cutTicks(float rpm, UpgradeStats ups) {
        int base = Math.max(20, Math.round(BASE_TICKS * 64f / Math.max(MIN_RPM, rpm)));
        return ups.ticks(base);
    }

    /**
     * One cut: with the drive at {@link #MIN_RPM} or more, dresses up to {@code jobs} x {@link #BATCH} blocks from the
     * bed onto the tables in the form set. Returns how many were made. GameTests pass their own speed.
     */
    static int cut(FormedMachine m, ServerLevel level, float rpm, int jobs) {
        if (rpm < MIN_RPM) return 0;
        YardStore y = YardStore.read(m.data(), level.registryAccess());
        if (y.count() == 0) return 0;
        ItemStack product = StoneDressing.product(level, ID, y.kind(), YardPanel.form(m));
        if (product.isEmpty()) return 0;
        int n = Math.min(Math.min(y.count(), Math.max(1, jobs) * BATCH), y.room(product));
        if (n <= 0) return 0;
        var stone = y.kind();
        y.use(n);
        y.lay(product, n);
        ProcessWork.commit(m, m.data().getInt(PERIOD), new ProcessWork.Batch().add(stone,n), new ProcessWork.Batch().add(product,n));
        MachineRecord.add(m, n);
        save(m, level, y);
        level.playSound(null, m.controllerPos(), SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 0.7f, 0.9f);
        return n;
    }

    /** The drive's speed at the kept shaft behind the saw (RPM, unsigned). */
    static float speed(FormedMachine m) {
        Optional<BlockPos> drive = m.layout().cellsOf(DRIVE).stream().findFirst().map(m::worldPos);
        return drive.map(p -> KineticSpeed.at(m.level(), p)).orElse(0f);
    }

    /** What the bed holds: {@link YardStore#BED} blocks times the capacity upgrades. */
    static int bedCap(FormedMachine m) {
        return MachinePanels.upgrades(m).stats().scaled(YardStore.BED);
    }

    static void save(FormedMachine m, Level level, YardStore y) {
        y.write(m.data(), level.registryAccess());
        ProcessFeed.stock(m, y.count());
        m.changed();
    }

    @Override
    public void formed(FormedMachine m) {
        new YardStore().write(m.data(), m.level().registryAccess());
        m.data().putLong(NEXT, m.level().getGameTime() + BASE_TICKS);
        m.data().putInt(PERIOD, BASE_TICKS);
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        m.layout().cellsOf(DRIVE).stream().findFirst().map(m::worldPos).ifPresent(p -> FormedStress.set(level, p, 0f));
        YardStore y = YardStore.read(m.data(), level.registryAccess());
        BlockPos at = m.controllerPos();
        for (ItemStack s : y.clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, s);
        for (ItemStack s : y.lift(-1)) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, s);
        m.data().remove(YardStore.TAG);
    }

    // ---- Panel and plate (YardPanel) ----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return YardPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return YardPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return YardPanel.flow(m); }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine m) { return YardPanel.recipe(m); }

    @Override
    public List<MachineSettings.Def> settings() { return YardPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // driven, not worked by hands

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return YardPanel.act(m, player, action, arg, value);
    }
}
