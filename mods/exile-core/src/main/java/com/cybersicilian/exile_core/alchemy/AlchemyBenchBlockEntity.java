package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.crafting.RackHost;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Alchemy bench's block entity: it holds nothing itself, and is here so the bench can stand up the recipe-card rack
 * ({@link RackHost}) as the apothecary's hub (Ian, 2026-12-03). Picks go to {@link ApothecaryBench#pick}. Its plate opens
 * the apothecary's panel ({@link ApothecaryPanel}), and while it runs its courier fills and bottles the room's
 * cauldrons ({@link ApothecaryHub}, #2675); that state lives in the panel's attachment.
 */
@KeepsState.Exempt("keeps nothing of its own: the rack, and the apothecary's courier in its panel attachment")
public final class AlchemyBenchBlockEntity extends BlockEntity implements RackHost, MachineHost.Hosted {
    /** How often the plate is read again while nothing is clicked. */
    private static final long PLATE_TICKS = 100;

    public AlchemyBenchBlockEntity(BlockPos pos, BlockState state) { super(AlchemyRegistry.BENCH_BE.get(), pos, state); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AlchemyBenchBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        ApothecaryPanel panel = new ApothecaryPanel(be);
        if (MachineSettings.running(panel) && ApothecaryHub.tick(sl, pos, panel.data())) be.setChanged();
        if ((level.getGameTime() + pos.asLong()) % PLATE_TICKS == 0) panel.refreshPlate();
    }

    @Override
    public void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max) {
        ApothecaryBench.pick(player, worldPosition, recipe, max);
    }

    /** The apothecary's panel (#2675), opened from the plate on the bench. */
    @Override
    public Optional<MachineHost> machineHost() { return Optional.of(new ApothecaryPanel(this)); }
}
