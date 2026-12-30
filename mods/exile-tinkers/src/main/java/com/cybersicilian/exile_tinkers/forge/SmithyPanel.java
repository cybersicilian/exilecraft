package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_core.crafting.StationPanel;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_tinkers.ExileTinkers;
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
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

/**
 * The smithy's panel (#2589, docs/crafting-stations.md § Smithy): a Tinkers' anvil on the smithy's ladder
 * ({@code exile_core:station_ladders/smithy}) is a ladder station whose block entity is Tinkers', so Core finds it
 * through the {@link MachineHost.Resolver} this registers. Its plate is riveted to the heel of the anvil's top. The
 * gauges are the tier its room carries ({@link StationPanel#tierGauge}), the piece's heat against its metal's working
 * heat, and how much of the part is drawn out. State is the part being forged, a piece too cold or too hard for this
 * anvil, else what the next tier lacks ({@link StationPanel#ladderState}); Flow is the piece, which a click lifts off as
 * an empty hand does; Recipe the part it becomes; Upgrades the anvil's own slots at its tier; Record the parts finished
 * ({@link WorkpieceBlockEntity}). The blows stay on the piece. The plate is read again at every lay, blow and lift.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class SmithyPanel extends BlockEntityHost<TinkerStationBlockEntity> {
    static final String KEY = "exile_tinkers.smithy.panel.";
    /** On the end of the anvil's top (10 by 6 texels, its middle 13 up), the side its long axis meets. */
    static final MachinePlates.Mount HEEL = MachinePlates.Mount.ofTexels(0.6f, 13, 0);

    private final StationTiers.Standing standing;

    private SmithyPanel(TinkerStationBlockEntity be, StationTiers.Standing standing) {
        super(be);
        this.standing = standing;
    }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) { e.enqueueWork(() -> MachinePanels.addHost(SmithyPanel::at)); }

    /** The finder: an anvil block entity whose block a station ladder names. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) { return of(level, pos).map(MachineHost.class::cast); }

    private static Optional<SmithyPanel> of(Level level, BlockPos pos) {
        Optional<ForgeTable.Anvil> metal = ForgeTable.anvilAt(level, pos);
        if (!(level.getBlockEntity(pos) instanceof TinkerStationBlockEntity anvil) || metal.isEmpty()) return Optional.empty();
        return SmithyTier.at(level, pos, metal.get()).map(s -> new SmithyPanel(anvil, s));   // a soft anvil reads tier 1 (#2132)
    }

    /** Reads the plate of the anvil at {@code anvil} again (a piece laid, struck or lifted). Server side. */
    static void refresh(Level level, BlockPos anvil) {
        if (!level.isClientSide) of(level, anvil).ifPresent(SmithyPanel::refreshPlate);
    }

    /** A part came off the anvil at {@code anvil}: the panel's Record. */
    static void made(Level level, BlockPos anvil) {
        if (!level.isClientSide && level.getBlockEntity(anvil) instanceof TinkerStationBlockEntity be) MachineRecord.add(BlockEntityHost.store(be), 1);
    }

    private Optional<WorkpieceBlockEntity> workpiece() {
        Level level = be.getLevel();
        return level != null && level.getBlockEntity(be.getBlockPos().above()) instanceof WorkpieceBlockEntity w && !w.piece().isEmpty()
                ? Optional.of(w) : Optional.empty();
    }

    private static Optional<Work> work(WorkpieceBlockEntity w) { return Optional.ofNullable(w.piece().get(Forge.WORK.get())); }

    private long now() { return be.getLevel() == null ? 0L : be.getLevel().getGameTime(); }

    /** The share of the part drawn out, 0 before the first blow. */
    private static float drawn(Work work) { return work.draw().metal().count() / (float) Math.max(1, work.draw().piece().count()); }

    @Override
    public Component name() { return be.getBlockState().getBlock().getName(); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.ofAct(standing.tier().act()); }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.of(BlockPlates.Placing.onSide(be.getBlockState(), Direction.EAST, HEEL)); }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        Optional<WorkpieceBlockEntity> w = workpiece();
        Optional<ForgeTable.Metal> metal = w.flatMap(x -> ForgeTable.metalFor(x.piece()));
        double temp = w.map(x -> Heat.of(x.piece(), now())).orElse(0.0);
        float heat = metal.map(m -> (float) Math.min(1.0, temp / Math.max(1.0, m.workTemp()))).orElse(0f);
        Optional<Work> work = w.flatMap(SmithyPanel::work);
        Item part = w.map(x -> x.target().getItem()).filter(i -> i != Items.AIR).orElse(Items.IRON_INGOT);
        return List.of(StationPanel.tierGauge(be.getBlockState().getBlock().asItem(), standing),
                new MachinePanel.Gauge(Cue.Gauge.HEAT, w.map(x -> x.piece().getItem()).orElse(Items.IRON_INGOT), heat,
                        w.isPresent() ? String.valueOf(Math.round(temp)) : "-", w.isPresent() ? KEY + "unit.celsius" : "", KEY + "gauge.heat"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, part, work.map(SmithyPanel::drawn).orElse(0f),
                        work.map(x -> Math.round(drawn(x) * 100) + "%").orElse("-"), "", KEY + "gauge.drawn"));
    }

    @Override
    public MachinePanel.State state() {
        BlockPos top = be.getBlockPos().above();
        Optional<WorkpieceBlockEntity> w = workpiece();
        Optional<ForgeTable.Metal> metal = w.flatMap(x -> ForgeTable.metalFor(x.piece()));
        if (w.isPresent() && metal.isPresent()) {
            ItemStack piece = w.get().piece();
            Optional<ForgeTable.Anvil> anvil = ForgeTable.anvilAt(be.getLevel(), be.getBlockPos());
            if (anvil.isPresent() && anvil.get().tier() < metal.get().anvil())
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.too_hard", piece.getHoverName()))
                        .pointing(top, piece.copyWithCount(1));
            if (!metal.get().coldWork() && Heat.of(piece, now()) < metal.get().workTemp())
                return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.cold", piece.getHoverName()))
                        .pointing(top, piece.copyWithCount(1));
            Optional<Work> work = work(w.get());
            if (work.isPresent())
                return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.forging",
                        w.get().target().getHoverName(), Math.round(drawn(work.get()) * 100) + "%"));
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.ready", piece.getHoverName()));
        }
        return StationPanel.ladderState(be.getLevel(), be.getBlockPos(), standing);
    }

    @Override
    public MachinePanel.Flow flow() {
        Optional<WorkpieceBlockEntity> w = workpiece();
        List<MachinePanel.Buffer> in = w.map(x -> List.of(new MachinePanel.Buffer(x.piece().copy(), 1f, Cue.Gauge.HEAT.tint, false,
                Component.translatable(KEY + "flow.piece")))).orElse(List.of());
        return new MachinePanel.Flow(in, w.flatMap(SmithyPanel::work).map(SmithyPanel::drawn).orElse(0f), List.of())
                .controls(MachinePanel.Buffer.TAKE, 0);
    }

    @Override
    public MachinePanel.Recipe recipe() {
        ItemStack part = workpiece().map(WorkpieceBlockEntity::target).orElse(ItemStack.EMPTY);
        return part.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(List.of(part.copy()), false);
    }

    @Override
    public MultiblockDefinition.UpgradeSpec upgradeSpec() {
        return new MultiblockDefinition.UpgradeSpec(MachineUpgrades.DEFAULT_SLOTS, standing.tier().act());
    }

    /** A click on the piece lifts it off the anvil into the hand or the pack, as an empty hand on it does. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        Optional<WorkpieceBlockEntity> w = workpiece();
        if (!MachinePanels.TAKE.equals(action) || !MachinePanels.IN.equals(arg) || w.isEmpty()) return false;
        ItemStack taken = w.get().takePiece();
        player.serverLevel().removeBlock(w.get().getBlockPos(), false);
        MachinePanels.give(player, taken);
        return true;
    }
}
