package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.Turned;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Plates on hosts that are not formed machines (#2588, #2589): IE's kept machines, the ladder benches, the Cook's Table,
 * the lab's bench and the smithy's anvil keep their plate in {@link BlockEntityHost#PLATE}; a host on a block with no
 * block entity (the carpenter's shop's table) keeps it in its chunk ({@link CellHost}). Both sync to clients near them;
 * the client notes each holder that has one, and {@code ui/client/machine/HostPlateRenderer} draws them with the formed
 * machines' plate ({@code MachinePlate}). An empty-handed use on the plate opens the host's panel, on both sides,
 * before the block sees the click; a use anywhere else on a host, or placing one, reads its plate again, so a host that
 * reads it only when something happens shows one from the first touch.
 *
 * <p>The plate's cell is the host's own cell or the one in front of it; that keeps finding the owner of a clicked
 * plate a look at two cells, with no other mod's classes named here.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class BlockPlates {
    /** Block entities on this client that have been sent a plate; the renderer drops the ones gone or bare. */
    private static final Set<BlockEntity> PLATED = ConcurrentHashMap.newKeySet();
    /** Chunks on this client that have been sent cell panels (#2589). */
    private static final Set<LevelChunk> CHUNKS = ConcurrentHashMap.newKeySet();

    /** Where a host's plate stands: its cell as an offset from the host, the face it shows on, and how it sits there. */
    public record Placing(BlockPos control, Direction face, MachinePlates.Mount mount) {
        public Placing {
            if (!face.getAxis().isHorizontal()) throw new IllegalArgumentException("a plate faces sideways");
        }

        /** A full plate, centred on the face. */
        public Placing(BlockPos control, Direction face) { this(control, face, MachinePlates.Mount.FULL); }

        /** A plate on the host's own cell, on {@code north}'s side as the block faces north, turned the way it faces. */
        public static Placing onSide(BlockState state, Direction north, MachinePlates.Mount mount) {
            return new Placing(BlockPos.ZERO, Turned.side(north, Turned.facing(state)), mount);
        }

        /** The plate as it reads now, with at most {@link MachinePlates#MAX_GAUGES} of {@code gauges}. */
        public MachinePlates.Plate plate(MachinePanel.Era era, List<MachinePanel.Gauge> gauges) {
            List<MachinePanel.Gauge> shown = gauges.size() > MachinePlates.MAX_GAUGES ? gauges.subList(0, MachinePlates.MAX_GAUGES) : gauges;
            return new MachinePlates.Plate(control, face, era, List.copyOf(shown), mount);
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

    /** Client: a chunk was sent cell panels. */
    static void seen(LevelChunk chunk) { CHUNKS.add(chunk); }

    /** Client: the block entities that were sent a plate, for the renderer (which removes the stale ones). */
    public static Set<BlockEntity> plated() { return PLATED; }

    /** Client: the chunks that were sent cell panels, for the renderer (which removes the unloaded ones). */
    public static Set<LevelChunk> platedChunks() { return CHUNKS; }

    /** The plates a chunk's cells show, by the cell each host stands on. */
    public static Map<BlockPos, MachinePlates.Plate> of(LevelChunk chunk) { return CellHost.plates(chunk); }

    /** The cell a plate stands on, in world positions. */
    public static BlockPos cell(BlockEntity be, MachinePlates.Plate plate) { return be.getBlockPos().offset(plate.control()); }

    /**
     * The host whose plate is on {@code face} of {@code clicked} under the hit point {@code hit}: the block entity or
     * cell host there, else the one behind that face. Empty when there is none.
     */
    public static Optional<BlockPos> owner(Level level, BlockPos clicked, Direction face, Vec3 hit) {
        Vec3 fromCentre = hit.subtract(Vec3.atCenterOf(clicked));
        for (BlockPos at : new BlockPos[] {clicked, clicked.relative(face.getOpposite())}) {
            Optional<MachinePlates.Plate> plate = plateAt(level, at);
            if (plate.isPresent() && plate.get().face() == face && at.offset(plate.get().control()).equals(clicked)
                    && plate.get().covers(fromCentre)) return Optional.of(at);
        }
        return Optional.empty();
    }

    /** The plate of the host at {@code at}: its block entity's, else its cell's. */
    static Optional<MachinePlates.Plate> plateAt(Level level, BlockPos at) {
        if (!level.isLoaded(at)) return Optional.empty();
        BlockEntity be = level.getBlockEntity(at);
        if (be != null) return of(be);
        return level.isLoaded(at) ? CellHost.plate(level.getChunkAt(at), at) : Optional.empty();
    }

    /**
     * An empty main hand on a plate opens its host's panel and takes the click, on both sides. Any other use of a host
     * (server side) reads its plate again before the block sees the click.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getHand() != InteractionHand.MAIN_HAND || e.getFace() == null) return;
        Optional<BlockPos> owner = e.getItemStack().isEmpty()
                ? owner(e.getLevel(), e.getPos(), e.getFace(), e.getHitVec().getLocation()) : Optional.empty();
        if (owner.isEmpty()) {
            if (e.getLevel() instanceof ServerLevel level) MachinePanels.host(level, e.getPos()).ifPresent(MachineHost::refreshPlate);
            return;
        }
        if (e.getEntity() instanceof ServerPlayer sp) {
            var plate = plateAt(e.getLevel(), owner.get());
            if (plate.isPresent()) MachinePanels.host(sp.serverLevel(), owner.get())
                    .ifPresent(host -> MachinePanels.atPlate(sp, host, plate.get(), e.getHitVec()));
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** A host set down shows its plate at once. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPlaced(BlockEvent.EntityPlaceEvent e) {
        if (!e.isCanceled() && e.getLevel() instanceof ServerLevel level) MachinePanels.host(level, e.getPos()).ifPresent(MachineHost::refreshPlate);
    }
}
