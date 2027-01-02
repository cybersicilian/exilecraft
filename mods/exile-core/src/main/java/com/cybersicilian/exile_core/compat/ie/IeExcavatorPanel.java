package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.excavator.ExcavatorHandler;
import blusunrize.immersiveengineering.api.excavator.MineralMix;
import blusunrize.immersiveengineering.api.excavator.MineralVein;
import blusunrize.immersiveengineering.api.excavator.MineralWorldInfo;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockLevel;
import blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.BucketWheelLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.ExcavatorLogic;
import blusunrize.immersiveengineering.common.config.IEServerConfig;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.mixin.compat.ie.ExcavatorStateAccess;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The machine panel of Immersive Engineering's excavator (#2591, docs/multiblock-look-and-panels.md § Part 2), hosted
 * over IE's multiblock master like the kept furnaces ({@link IeFurnacePanel}). Its plate stands on the cell of IE's own
 * redstone control (the back row's outer side, IE's template cell 0,1,5), outward. The gauges are the power it holds,
 * the vein under the wheel (what is left of it) and the wheel's swing to its next bucket; State says what it digs, or
 * what stops it: no wheel, no vein, a vein worked out, no power, or IE's own redstone control. Recipe shows the vein's
 * ores. Settings are Run/Hold and the redstone rule: a hold skips IE's tick and stills the wheel
 * ({@code MultiblockMasterPanelMixin}, {@link ExcavatorStateAccess}). It reads no upgrades and nobody works it by hand.
 * Loaded only with IE.
 */
final class IeExcavatorPanel extends BlockEntityHost<MultiblockBlockEntityMaster<?>> {
    static final String KEY = IeFurnacePanel.KEY;
    /** IE's excavator and sample drill are Act 6's prospecting (docs/progression/ages.md). */
    static final int ACT = 6;
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    /** The wheel digs a bucket every 45 degrees of its turn. */
    static final float BUCKET_DEGREES = 45f;

    private final ExcavatorLogic.State state;
    private final IMultiblockContext<?> ctx;
    private final IMultiblockLevel mb;

    private IeExcavatorPanel(MultiblockBlockEntityMaster<?> be, ExcavatorLogic.State state, IMultiblockContext<?> ctx) {
        super(be);
        this.state = state;
        this.ctx = ctx;
        this.mb = ctx.getLevel();
    }

    /** The panel of an excavator's master; empty for any other block entity. */
    static Optional<IeExcavatorPanel> of(BlockEntity be) {
        if (!(be instanceof MultiblockBlockEntityMaster<?> master)) return Optional.empty();
        IMultiblockContext<?> ctx = master.getHelper().getContext();
        if (ctx == null || !(master.getHelper().getState() instanceof ExcavatorLogic.State s)) return Optional.empty();
        return Optional.of(new IeExcavatorPanel(master, s, ctx));
    }

    /** The {@code MachinePanels.addHost} finder: an excavator's master at {@code pos}, or the master of the part there. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        return IeFurnacePanel.master(level, pos).flatMap(IeExcavatorPanel::of).map(MachineHost.class::cast);
    }

    /**
     * Each server tick of an IE master, before IE's own: reads an excavator's plate again now and then, and says whether
     * its settings hold it; a held excavator and its wheel stand still. False for every other multiblock.
     */
    static boolean held(BlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level)) return false;
        Optional<IeExcavatorPanel> host = of(be);
        if (host.isEmpty()) return false;
        if (Math.floorMod(level.getGameTime() + be.getBlockPos().asLong(), MachinePlates.REFRESH_TICKS) == 0) host.get().refreshPlate();
        boolean held = be.hasData(BlockEntityHost.DATA) && !MachineSettings.running(host.get());
        if (held) host.get().still();
        else if (host.get().state.isActive() && Math.floorMod(level.getGameTime() + be.getBlockPos().asLong(), 200) == 0) {
            com.cybersicilian.exile_core.world.Provocations.onDeepDrill(level, be.getBlockPos());
        }
        return held;
    }

    /** Stops the excavator and its wheel where they are, once (IE's tick, skipped, would have kept them turning). */
    private void still() {
        boolean changed = false;
        if (state.isActive()) {
            ((ExcavatorStateAccess) (Object) state).exile$setActive(false);
            changed = true;
        }
        Optional<BucketWheelLogic.State> wheel = wheel();
        if (wheel.isPresent() && wheel.get().active) {
            wheel.get().active = false;
            changed = true;
        }
        if (changed) {
            ctx.markDirtyAndSync();
            wheelMaster().map(w -> w.getHelper().getContext()).ifPresent(IMultiblockContext::markDirtyAndSync);
        }
    }

    // ---- What it reads ---------------------------------------------------------------------------------------

    /** The bucket wheel's master, where IE looks for it. */
    private Optional<MultiblockBlockEntityMaster<?>> wheelMaster() {
        if (mb.getBlockEntity(ExcavatorLogic.WHEEL_CENTER) instanceof MultiblockBlockEntityMaster<?> m) return Optional.of(m);
        return Optional.empty();
    }

    private Optional<BucketWheelLogic.State> wheel() {
        Optional<MultiblockBlockEntityMaster<?>> m = wheelMaster();
        if (m.isPresent() && m.get().getHelper().getState() instanceof BucketWheelLogic.State s) return Optional.of(s);
        return Optional.empty();
    }

    boolean wheelPresent() { return wheel().isPresent(); }

    /** The heaviest vein under the wheel (IE draws among them by weight each bucket); none off every vein. */
    Optional<MineralVein> vein() {
        Level level = be.getLevel();
        if (level == null) return Optional.empty();
        MineralWorldInfo info = ExcavatorHandler.getMineralWorldInfo(level, mb.toAbsolute(ExcavatorLogic.WHEEL_CENTER));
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

    private Optional<MineralMix> mineral(MineralVein v) { return Optional.ofNullable(be.getLevel() == null ? null : v.getMineral(be.getLevel())); }

    /** Share of the vein left, 1 for a vein that never runs out (IE's yield 0). */
    static float left(MineralVein v) {
        int yield = ExcavatorHandler.mineralVeinYield;
        return yield <= 0 ? 1f : Math.max(0f, 1f - v.getDepletion() / (float) yield);
    }

    private float swing() {
        return wheel().filter(w -> w.active).map(w -> (w.rotation % BUCKET_DEGREES) / BUCKET_DEGREES).orElse(0f);
    }

    private Item ore(MineralVein v) {
        return mineral(v).filter(m -> !m.outputs.isEmpty()).map(m -> m.outputs.get(0).stack().get().getItem()).orElse(Items.RAW_IRON);
    }

    // ---- The panel -----------------------------------------------------------------------------------------

    @Override
    public Component name() { return be.getBlockState().getBlock().getName(); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.ofAct(ACT); }

    /** Outward from the redstone control's cell, which stands beside the master on the back row. */
    @Override
    protected Optional<BlockPlates.Placing> plateAt() {
        BlockPos cell = mb.toAbsolute(ExcavatorLogic.REDSTONE_POS), out = mb.toAbsolute(ExcavatorLogic.REDSTONE_POS.offset(-1, 0, 0));
        Direction face = Direction.fromDelta(out.getX() - cell.getX(), 0, out.getZ() - cell.getZ());
        if (face == null) return Optional.empty();
        return Optional.of(new BlockPlates.Placing(cell.subtract(be.getBlockPos()), face));
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        List<MachinePanel.Gauge> out = new ArrayList<>(3);
        out.add(IePanels.power(state.getEnergy()));
        Optional<MineralVein> v = vein();
        out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, v.map(this::ore).orElse(Items.GRAVEL), v.map(IeExcavatorPanel::left).orElse(0f),
                v.map(x -> IePanels.percent(left(x))).orElse("-"), "", KEY + "gauge.vein"));
        out.add(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.IRON_PICKAXE, swing(), state.isActive() ? IePanels.percent(swing()) : "-", "",
                KEY + "gauge.bucket"));
        return out;
    }

    @Override
    public MachinePanel.State state() {
        BlockPos control = mb.toAbsolute(ExcavatorLogic.REDSTONE_POS), wheelAt = mb.toAbsolute(ExcavatorLogic.WHEEL_CENTER);
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        if (wheel().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.no_wheel")).pointing(wheelAt, ItemStack.EMPTY);
        Optional<MineralVein> v = vein();
        if (v.isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.no_vein")).pointing(wheelAt, ItemStack.EMPTY);
        Component ore = new ItemStack(ore(v.get())).getHoverName();
        if (v.get().isDepleted())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.worked_out", ore)).pointing(wheelAt, ItemStack.EMPTY);
        if (state.isActive())
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.digging", ore, IePanels.percent(left(v.get()))));
        if (state.getEnergy().getEnergyStored() < IEServerConfig.MACHINES.excavator_consumption.get())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.power")).pointing(control, ItemStack.EMPTY);
        if (!state.rsState.isEnabled(ctx))
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.ie_redstone")).pointing(control, ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.idle"));
    }

    @Override
    public MachinePanel.Flow flow() { return new MachinePanel.Flow(List.of(), swing(), List.of()); }

    /** The vein's ores, the likeliest first: what the wheel brings up. */
    @Override
    public MachinePanel.Recipe recipe() {
        List<ItemStack> ores = vein().flatMap(this::mineral).map(m -> m.outputs.stream()
                .sorted((a, b) -> Float.compare(b.chance(), a.chance())).limit(8).map(s -> s.stack().get().copy()).toList()).orElse(List.of());
        return ores.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(ores, false);
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    /** The excavator's blocks (3 wide, 3 high, 6 long; the wheel is its own multiblock). */
    @Override
    public List<BlockPos> footprint() {
        List<BlockPos> out = new ArrayList<>(54);
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 6; z++) out.add(mb.toAbsolute(new BlockPos(x, y, z)));
        return out;
    }

    /** A redstone signal into any of its blocks counts for the redstone setting. */
    @Override
    public List<BlockPos> signalCells() { return footprint(); }
}
