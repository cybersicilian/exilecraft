package com.cybersicilian.exile_core.compat.ie;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockLevel;
import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockState;
import blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.AdvBlastFurnaceLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.BlastFurnaceLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.FurnaceHandler;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The machine panel of Immersive Engineering's kept furnaces (#2588, docs/multiblock-look-and-panels.md § Part 2): the
 * coke oven, the blast furnace and the improved blast furnace, hosted over IE's multiblock master block entity. Its
 * plate stands on the block a hammer forms the furnace from (the middle of its front, IE's template cell 1,1,2), and
 * an empty hand there opens the panel ({@link BlockPlates#onUse}). State says what it bakes or lacks; the gauges are
 * the bake's progress, the creosote tank or the fuel's burn, and the output; Flow takes and puts the furnace's stacks;
 * Settings are Run/Hold and the redstone rule, which stop the furnace where it is
 * ({@code mixin/compat/ie/MultiblockMasterPanelMixin}); Upgrades read the same blocks the furnace does
 * ({@code FurnaceHandlerUpgradesMixin}). Nobody works it by hand, so the Crew band stays empty. The coke oven is also
 * a process hub: its yard's courier carries coal in and coke and creosote out, a row per load on the Jobs band
 * ({@link IeCokeYard}, #2729). Loaded only with IE.
 */
final class IeFurnacePanel extends BlockEntityHost<MultiblockBlockEntityMaster<?>> {
    static final String KEY = "exile_core.ie.panel.";
    /** IE's coke oven is an Act 4 build, and the blast furnaces with it (as {@code FurnaceHandlerUpgradesMixin}). */
    static final int ACT = 4;
    /** The hammered block, where the plate stands, in IE's template cells. */
    static final BlockPos FRONT = new BlockPos(1, 1, 2);
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    /** The coke oven's, with its yard's courier on or off ({@link IeCokeYard}, #2729). */
    static final List<MachineSettings.Def> COKE_SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE, IeCokeYard.SETTING);
    static final MultiblockDefinition.UpgradeSpec UPGRADES = new MultiblockDefinition.UpgradeSpec(MachineUpgrades.DEFAULT_SLOTS, ACT);
    static final int TANK_BUCKETS = CokeOvenLogic.TANK_CAPACITY / 1000;

    /** Which furnace, with its height in blocks and its slots: in (input, fuel) and out (product, slag). */
    enum Kind {
        COKE_OVEN(3, new int[] {CokeOvenLogic.INPUT_SLOT}, new int[] {CokeOvenLogic.OUTPUT_SLOT}, Items.CHARCOAL),
        BLAST_FURNACE(3, new int[] {0, 1}, new int[] {2, 3}, Items.IRON_INGOT),
        IMPROVED_BLAST_FURNACE(4, new int[] {0, 1}, new int[] {2, 3}, Items.IRON_INGOT);

        final int height;
        final int[] in, out;
        /** The output gauge's icon while the output slot is empty. */
        final Item product;

        Kind(int height, int[] in, int[] out, Item product) {
            this.height = height;
            this.in = in;
            this.out = out;
            this.product = product;
        }

        static Optional<Kind> of(IMultiblockState state) {
            if (state instanceof CokeOvenLogic.State) return Optional.of(COKE_OVEN);
            if (state instanceof AdvBlastFurnaceLogic.State) return Optional.of(IMPROVED_BLAST_FURNACE);
            if (state instanceof BlastFurnaceLogic.State) return Optional.of(BLAST_FURNACE);
            return Optional.empty();
        }
    }

    private final Kind kind;
    private final IMultiblockState state;
    private final IMultiblockLevel mb;

    private IeFurnacePanel(MultiblockBlockEntityMaster<?> be, Kind kind, IMultiblockState state, IMultiblockLevel mb) {
        super(be);
        this.kind = kind;
        this.state = state;
        this.mb = mb;
    }

    /** The panel of a kept furnace's master; empty for any other block entity. */
    static Optional<IeFurnacePanel> of(BlockEntity be) {
        if (!(be instanceof MultiblockBlockEntityMaster<?> master)) return Optional.empty();
        IMultiblockState state = master.getHelper().getState();
        IMultiblockContext<?> ctx = master.getHelper().getContext();
        if (state == null || ctx == null) return Optional.empty();
        return Kind.of(state).map(k -> new IeFurnacePanel(master, k, state, ctx.getLevel()));
    }

    /** The {@link MachinePanels#addHost} finder: a kept furnace's master at {@code pos}, or the master of the part there. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        return master(level, pos).flatMap(IeFurnacePanel::of).map(MachineHost.class::cast);
    }

    /** The IE master block entity at {@code pos}, or the master of the multiblock part there (any kept machine). */
    static Optional<BlockEntity> master(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MultiblockBlockEntityMaster<?>) return Optional.of(be);
        if (!(be instanceof IMultiblockBE<?> part)) return Optional.empty();
        IMultiblockContext<?> ctx = part.getHelper().getContext();
        if (ctx == null) return Optional.empty();
        BlockPos at = ctx.getLevel().toAbsolute(part.getHelper().getMultiblock().masterPosInMB());
        return level.isLoaded(at) ? Optional.ofNullable(level.getBlockEntity(at)) : Optional.empty();
    }

    /**
     * Each server tick of an IE master, before IE's own (from the mixin): reads a kept furnace's plate again now and
     * then, and says whether its settings hold it. False for every other multiblock.
     */
    static boolean held(BlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level)) return false;
        Optional<IeFurnacePanel> host = of(be);
        if (host.isEmpty()) return false;
        if (Math.floorMod(level.getGameTime() + be.getBlockPos().asLong(), MachinePlates.REFRESH_TICKS) == 0) host.get().refreshPlate();
        boolean held = be.hasData(BlockEntityHost.DATA) && !MachineSettings.running(host.get());
        if (!held && host.get().state instanceof CokeOvenLogic.State coke) IeCokeYard.tick(level, be, coke, host.get().byHand());   // #2729
        return held;
    }

    /** Whether the coke oven's Yard setting is By hand (no data yet: the courier carries). */
    private boolean byHand() {
        return be.hasData(BlockEntityHost.DATA) && MachineSettings.get(this, IeCokeYard.SETTING) == 1;
    }

    // ---- What the furnace holds ----------------------------------------------------------------------------

    private IItemHandlerModifiable inventory() {
        return state instanceof CokeOvenLogic.State coke ? coke.getInventory() : ((FurnaceHandler.IFurnaceEnvironment<?>) state).getInventory();
    }

    /** The blast furnaces' process and fuel figures; the coke oven keeps its own and burns no fuel. */
    private Optional<ContainerData> furnaceView() {
        if (state instanceof AdvBlastFurnaceLogic.State adv) return Optional.of(adv.getStateView());
        if (state instanceof BlastFurnaceLogic.State blast) return Optional.of(blast.getStateView());
        return Optional.empty();
    }

    /** Ticks left on the bake, counting down; 0 when nothing bakes. */
    private int process() {
        if (state instanceof CokeOvenLogic.State coke) return coke.get(CokeOvenLogic.State.BURN_TIME);
        return furnaceView().map(FurnaceHandler.StateView::getProcess).orElse(0);
    }

    private int processMax() {
        if (state instanceof CokeOvenLogic.State coke) return coke.get(CokeOvenLogic.State.MAX_BURN_TIME);
        return furnaceView().map(FurnaceHandler.StateView::getMaxProcess).orElse(0);
    }

    private float progress() {
        int max = processMax(), left = process();
        return max <= 0 || left <= 0 ? 0f : Math.min(1f, 1f - left / (float) max);
    }

    private ItemStack slot(int i) { return inventory().getStackInSlot(i); }

    private static boolean full(ItemStack s) { return !s.isEmpty() && s.getCount() >= s.getMaxStackSize(); }

    private static float fill(ItemStack s) { return s.isEmpty() ? 0f : s.getCount() / (float) s.getMaxStackSize(); }

    // ---- The panel -----------------------------------------------------------------------------------------

    @Override
    public Component name() { return be.getBlockState().getBlock().getName(); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.ofAct(ACT); }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() {
        BlockPos cell = mb.toAbsolute(FRONT);
        BlockPos off = cell.subtract(be.getBlockPos());
        Direction face = Direction.fromDelta(Integer.signum(off.getX()), 0, Integer.signum(off.getZ()));
        if (face == null || off.getY() != 0 || Math.abs(off.getX()) + Math.abs(off.getZ()) != 1) return Optional.empty();
        return Optional.of(new BlockPlates.Placing(off, face));
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        List<MachinePanel.Gauge> out = new ArrayList<>(3);
        int left = process();
        out.add(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(), left > 0 ? Tell.Figure.time(left) : "-", "", KEY + "gauge.progress"));
        if (state instanceof CokeOvenLogic.State coke) {
            int amount = coke.getTank().getFluidAmount();
            out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BUCKET, amount / (float) CokeOvenLogic.TANK_CAPACITY,
                    amount / 1000 + "/" + TANK_BUCKETS, KEY + "unit.buckets", KEY + "gauge.creosote"));
        } else {
            Optional<ContainerData> view = furnaceView();
            int burn = view.map(FurnaceHandler.StateView::getBurnTime).orElse(0), last = view.map(FurnaceHandler.StateView::getLastBurnTime).orElse(0);
            ItemStack fuel = slot(kind.in[1]);
            out.add(new MachinePanel.Gauge(Cue.Gauge.FUEL, fuel.isEmpty() ? Items.COAL : fuel.getItem(), last <= 0 ? 0f : Math.min(1f, burn / (float) last),
                    burn > 0 ? Tell.Figure.time(burn) : "-", "", KEY + "gauge.fuel"));
        }
        ItemStack made = slot(kind.out[0]);
        out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, made.isEmpty() ? kind.product : made.getItem(), fill(made),
                String.valueOf(made.getCount()), "", KEY + "gauge.output"));
        return out;
    }

    @Override
    public MachinePanel.State state() {
        BlockPos front = mb.toAbsolute(FRONT);
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        ItemStack input = slot(kind.in[0]), made = slot(kind.out[0]);
        if (process() > 0)
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.working", input.getHoverName(), Tell.Figure.time(process())));
        if (full(made))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.full", made.getHoverName())).pointing(front, made.copy());
        if (state instanceof CokeOvenLogic.State coke && coke.getTank().getSpace() <= 0)
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.tank")).pointing(front, ItemStack.EMPTY);
        if (input.isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.empty")).pointing(front, ItemStack.EMPTY);
        if (kind != Kind.COKE_OVEN && slot(kind.in[1]).isEmpty() && furnaceView().map(FurnaceHandler.StateView::getBurnTime).orElse(0) <= 0)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.fuel")).pointing(front, ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.no_recipe", input.getHoverName()));
    }

    @Override
    public List<PanelResource> panelContents() {
        if (!(state instanceof CokeOvenLogic.State coke)) return List.of();
        var tank=coke.getTank();
        return List.of(PanelResource.tank("tank",-1,0,tank.getFluid(),CokeOvenLogic.TANK_CAPACITY));
    }

    @Override
    public MachinePanel.Flow flow() { return new MachinePanel.Flow(buffers(kind.in, "in"), progress(), buffers(kind.out, "out"))
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE); }

    private List<MachinePanel.Buffer> buffers(int[] slots, String side) {
        List<MachinePanel.Buffer> out = new ArrayList<>(slots.length);
        for (int i = 0; i < slots.length; i++) {
            ItemStack s = slot(slots[i]);
            out.add(new MachinePanel.Buffer(s.copy(), fill(s), Cue.Gauge.FILL.tint, false,
                    Component.translatable(KEY + "flow." + side + "." + (i == 0 ? "main" : "second"))));
        }
        return out;
    }

    @Override
    public List<MachineSettings.Def> settings() { return kind == Kind.COKE_OVEN ? COKE_SETTINGS : SETTINGS; }

    /** The coke oven's Jobs band: a row per load its yard's courier carries (#2729); none for the blast furnaces. */
    @Override
    public List<MachinePanel.Job> jobs() {
        if (!(state instanceof CokeOvenLogic.State coke) || !(be.getLevel() instanceof ServerLevel level)) return List.of();
        return IeCokeYard.jobs(level, be, coke, byHand(), MachineSettings.running(this));
    }

    @Override
    public MultiblockDefinition.UpgradeSpec upgradeSpec() { return UPGRADES; }

    /** The furnace's blocks, the same IE's upgrade read stands against (3×3×3, 3×4×3 for the improved blast furnace). */
    @Override
    public List<BlockPos> footprint() {
        List<BlockPos> out = new ArrayList<>(9 * kind.height);
        for (int x = 0; x < 3; x++) for (int y = 0; y < kind.height; y++) for (int z = 0; z < 3; z++) out.add(mb.toAbsolute(new BlockPos(x, y, z)));
        return out;
    }

    /** A redstone signal into any of its blocks counts for the redstone setting. */
    @Override
    public List<BlockPos> signalCells() { return footprint(); }

    /** A click takes a buffer's stack; a right-click puts the main-hand stack into an input. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        int[] side = MachinePanels.IN.equals(arg) ? kind.in : MachinePanels.OUT.equals(arg) ? kind.out : new int[0];
        if (value < 0 || value >= side.length) return false;
        int slot = side[value];
        IItemHandlerModifiable inv = inventory();
        switch (action) {
            case MachinePanels.TAKE -> {
                ItemStack s = inv.getStackInSlot(slot);
                if (s.isEmpty()) return false;
                inv.setStackInSlot(slot, ItemStack.EMPTY);
                MachinePanels.give(player, s.copy());
            }
            case MachinePanels.PUT -> {
                ItemStack hand = player.getMainHandItem();
                if (side != kind.in || hand.isEmpty()) return false;
                ItemStack rest = inv.insertItem(slot, hand.copy(), false);
                if (rest.getCount() == hand.getCount()) return false;
                player.setItemInHand(InteractionHand.MAIN_HAND, rest);
            }
            default -> {
                return false;
            }
        }
        be.setChanged();
        return true;
    }
}
