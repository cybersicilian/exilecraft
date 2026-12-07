package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Plates on block entity hosts (#2588): a host that is not a formed machine (IE's kept furnaces) keeps its plate in
 * {@link BlockEntityHost#PLATE}, which syncs to clients near it; the client notes each block entity that has one, and
 * {@code ui/client/machine/HostPlateRenderer} draws them with the formed machines' plate ({@code MachinePlate}). An
 * empty-handed use on the plate's face opens the host's panel, on both sides, before the block sees the click.
 *
 * <p>The plate's cell is the host's own cell or the one in front of it; that keeps finding the owner of a clicked
 * plate a look at two block entities, with no other mod's classes named here.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class BlockPlates {
    /** Block entities on this client that have been sent a plate; the renderer drops the ones gone or bare. */
    private static final Set<BlockEntity> PLATED = ConcurrentHashMap.newKeySet();

    /** Where a host's plate stands: its cell as an offset from the host's block entity, and the face it shows on. */
    public record Placing(BlockPos control, Direction face) {
        public Placing {
            if (!face.getAxis().isHorizontal()) throw new IllegalArgumentException("a plate faces sideways");
        }

        /** The plate as it reads now, with at most {@link MachinePlates#MAX_GAUGES} of {@code gauges}. */
        public MachinePlates.Plate plate(MachinePanel.Era era, List<MachinePanel.Gauge> gauges) {
            List<MachinePanel.Gauge> shown = gauges.size() > MachinePlates.MAX_GAUGES ? gauges.subList(0, MachinePlates.MAX_GAUGES) : gauges;
            return new MachinePlates.Plate(control, face, era, List.copyOf(shown));
        }
    }

    private BlockPlates() {}

    /** The plate a block entity shows, if it has one (client or server; never creates the attachment). */
    public static Optional<MachinePlates.Plate> of(BlockEntity be) {
        CompoundTag t = be.getExistingDataOrNull(BlockEntityHost.PLATE);
        return t == null || t.isEmpty() ? Optional.empty() : Optional.of(MachinePlates.Plate.load(t));
    }

    /** Writes a block entity's plate, syncing it to clients only when it changed; empty takes it away. Server side. */
    public static void refresh(BlockEntity be, Optional<MachinePlates.Plate> plate) {
        if (plate.isEmpty()) {
            if (be.hasData(BlockEntityHost.PLATE)) be.removeData(BlockEntityHost.PLATE);
            return;
        }
        CompoundTag now = plate.get().save();
        if (!now.equals(be.getExistingDataOrNull(BlockEntityHost.PLATE))) be.setData(BlockEntityHost.PLATE, now);
    }

    /** Client: a block entity was sent a plate (from the attachment's sync handler, which runs only on clients). */
    static void seen(BlockEntity be) { PLATED.add(be); }

    /** Client: the block entities that were sent a plate, for the renderer (which removes the stale ones). */
    public static Set<BlockEntity> plated() { return PLATED; }

    /** The cell a plate stands on, in world positions. */
    public static BlockPos cell(BlockEntity be, MachinePlates.Plate plate) { return be.getBlockPos().offset(plate.control()); }

    /**
     * The host whose plate is on {@code face} of {@code clicked}: the block entity there, else the one behind that
     * face. Empty when there is none.
     */
    public static Optional<BlockPos> owner(Level level, BlockPos clicked, Direction face) {
        for (BlockPos at : new BlockPos[] {clicked, clicked.relative(face.getOpposite())}) {
            BlockEntity be = level.getBlockEntity(at);
            if (be == null) continue;
            Optional<MachinePlates.Plate> plate = of(be);
            if (plate.isPresent() && plate.get().face() == face && cell(be, plate.get()).equals(clicked)) return Optional.of(at);
        }
        return Optional.empty();
    }

    /** An empty main hand on a plate opens its host's panel and takes the click, on both sides. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty() || e.getFace() == null) return;
        Optional<BlockPos> owner = owner(e.getLevel(), e.getPos(), e.getFace());
        if (owner.isEmpty()) return;
        if (e.getEntity() instanceof ServerPlayer sp) MachinePanels.open(sp, owner.get());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
