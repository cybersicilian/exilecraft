package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.excavator.ExcavatorHandler;
import blusunrize.immersiveengineering.api.excavator.MineralMix;
import blusunrize.immersiveengineering.api.excavator.MineralVein;
import blusunrize.immersiveengineering.api.excavator.MineralWorldInfo;
import blusunrize.immersiveengineering.common.blocks.metal.SampleDrillBlockEntity;
import blusunrize.immersiveengineering.common.config.IEServerConfig;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The machine panel of Immersive Engineering's core sample drill (#2591), hosted over its bottom block, which IE ticks.
 * Its plate stands on that block's front. The gauges are the power it holds, the core's progress, and the vein: shown
 * only once the core is up, so the drill still names the vein (docs/progression/ages.md, Act 6). State says it drills,
 * the core waits (ghosted at the drill), or what stops it: power, nothing beneath, IE's own redstone stop. Flow holds
 * the finished core, which a click takes. Settings are Run/Hold and the redstone rule: a hold skips IE's tick and stills
 * the bit ({@code SampleDrillPanelMixin}). Upgrades read the drill's three blocks, as {@code SampleDrillUpgradesMixin}
 * does. Starting a core stays the hand's use on the drill. Loaded only with IE.
 */
final class IeSampleDrillPanel extends BlockEntityHost<SampleDrillBlockEntity> {
    static final String KEY = IeFurnacePanel.KEY;
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    /** The grade {@code SampleDrillUpgradesMixin} reads the drill's upgrades at. */
    static final MultiblockDefinition.UpgradeSpec UPGRADES = new MultiblockDefinition.UpgradeSpec(MachineUpgrades.DEFAULT_SLOTS, 4);
    /** A plate on the drill's frame, smaller than a machine's. */
    static final MachinePlates.Mount FRAME = new MachinePlates.Mount(0.6f, 0f, 0f);

    private IeSampleDrillPanel(SampleDrillBlockEntity be) { super(be); }

    /** The panel of a sample drill's bottom block (the one IE ticks), from any of its three. */
    static Optional<IeSampleDrillPanel> of(BlockEntity be) {
        if (!(be instanceof SampleDrillBlockEntity drill)) return Optional.empty();
        SampleDrillBlockEntity master = drill.isDummy() ? drill.master() : drill;
        return master == null ? Optional.empty() : Optional.of(new IeSampleDrillPanel(master));
    }

    /** The {@code MachinePanels.addHost} finder. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        return of(level.getBlockEntity(pos)).map(MachineHost.class::cast);
    }

    /** Each server tick of the drill, before IE's: its plate now and then, and whether its settings hold it. */
    static boolean held(BlockEntity drill) {
        if (!(drill instanceof SampleDrillBlockEntity be) || be.isDummy() || !(be.getLevel() instanceof ServerLevel level)) return false;
        IeSampleDrillPanel host = new IeSampleDrillPanel(be);
        if (Math.floorMod(level.getGameTime() + be.getBlockPos().asLong(), MachinePlates.REFRESH_TICKS) == 0) host.refreshPlate();
        boolean held = be.hasData(BlockEntityHost.DATA) && !MachineSettings.running(host);
        if (held && be.isRunning) {
            be.isRunning = false;   // the bit stops turning; IE sets it again when it runs
            host.synced();
        } else if (!held && be.isRunning && Math.floorMod(level.getGameTime() + be.getBlockPos().asLong(), 200) == 0) {
            com.cybersicilian.exile_core.world.Provocations.onDeepDrill(level, be.getBlockPos());
        }
        return held;
    }

    private void synced() {
        be.setChanged();
        if (be.getLevel() != null) be.getLevel().sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The heaviest vein under the drill, the one its core names; none off every vein. */
    private Optional<MineralVein> vein() {
        if (be.getLevel() == null) return Optional.empty();
        MineralWorldInfo info = ExcavatorHandler.getMineralWorldInfo(be.getLevel(), be.getBlockPos());
        if (info == null) return Optional.empty();
        MineralVein best = null;
        int weight = -1;
        for (Pair<MineralVein, Integer> p : info.getAllVeins()) {
            if (p.getSecond() > weight) {
                best = p.getFirst();
                weight = p.getSecond();
            }
        }
        return Optional.ofNullable(best);
    }

    private Item ore(MineralVein v) {
        MineralMix m = be.getLevel() == null ? null : v.getMineral(be.getLevel());
        return m == null || m.outputs.isEmpty() ? Items.RAW_IRON : m.outputs.get(0).stack().get().getItem();
    }

    @Override
    public Component name() { return be.getBlockState().getBlock().getName(); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.ofAct(IeExcavatorPanel.ACT); }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.of(BlockPlates.Placing.onSide(be.getBlockState(), Direction.NORTH, FRAME)); }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        float progress = be.getSampleProgress();
        Optional<MineralVein> v = be.isSamplingFinished() || !be.sample.isEmpty() ? vein() : Optional.empty();
        return List.of(IePanels.power(be.energyStorage),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, Math.min(1f, progress), be.process > 0 ? IePanels.percent(progress) : "-", "",
                        KEY + "gauge.core"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, v.map(this::ore).orElse(Items.GRAVEL), v.map(IeExcavatorPanel::left).orElse(0f),
                        v.map(x -> IePanels.percent(IeExcavatorPanel.left(x))).orElse("-"), "", KEY + "gauge.vein"));
    }

    @Override
    public MachinePanel.State state() {
        BlockPos at = be.getBlockPos();
        if (!be.sample.isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.core_ready")).pointing(at, be.sample.copy());
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        if (be.isRunning)
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.drilling", IePanels.percent(be.getSampleProgress())));
        if (be.process <= 0) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.start")).pointing(at, ItemStack.EMPTY);
        if (be.energyStorage.getEnergyStored() < IEServerConfig.MACHINES.coredrill_consumption.get())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.power")).pointing(at, ItemStack.EMPTY);
        if (be.getLevel() != null && be.getLevel().isEmptyBlock(at.below()))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.no_ground")).pointing(at.below(), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.ie_redstone")).pointing(at, ItemStack.EMPTY);
    }

    @Override
    public MachinePanel.Flow flow() {
        List<MachinePanel.Buffer> out = be.sample.isEmpty() ? List.of()
                : List.of(new MachinePanel.Buffer(be.sample.copy(), 1f, Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.core")));
        return new MachinePanel.Flow(List.of(), Math.min(1f, be.getSampleProgress()), out)
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    @Override
    public MultiblockDefinition.UpgradeSpec upgradeSpec() { return UPGRADES; }

    /** The drill's three blocks, which its upgrades stand against. */
    @Override
    public List<BlockPos> footprint() { return List.of(be.getBlockPos(), be.getBlockPos().above(), be.getBlockPos().above(2)); }

    @Override
    public List<BlockPos> signalCells() { return footprint(); }

    /** A click on the finished core takes it, as a use on the drill does. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.TAKE.equals(action) || !MachinePanels.OUT.equals(arg) || be.sample.isEmpty()) return false;
        MachinePanels.give(player, be.sample.copy());
        be.sample = ItemStack.EMPTY;
        synced();
        return true;
    }
}
