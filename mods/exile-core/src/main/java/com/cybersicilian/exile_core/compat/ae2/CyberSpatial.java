package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.features.IPlayerRegistry;
import appeng.api.implementations.items.ISpatialStorageCell;
import appeng.spatial.SpatialStoragePlot;
import appeng.spatial.SpatialStoragePlotManager;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cyber.CyberBays;
import com.cybersicilian.exile_core.cyber.CyberData;
import com.cybersicilian.exile_core.cyber.Cyberspace;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Spatial IO into Cyberspace (#2375, #3485; Ian, 2026-12-13). AE2's Spatial IO Port keeps its verb and its Act 9
 * gate, but a captured build no longer goes to AE2's spatial dimension: it is set down at full size in its owner's
 * Cyberspace, in a bay of its own beside the store's floor ({@link CyberBays}), and the port swaps it back as Spatial
 * IO always has. The hooks are in {@code mixin/compat/ae2/SpatialCellCyberspaceMixin} (the cell's transition) and
 * {@code SpatialSwapPlayersMixin} (the swap itself).
 *
 * <p>The calls, as agent defaults (DESIGN-CALLS § "Spatial IO is replaced by moving a build into Cyberspace"):
 * <ul>
 *   <li><b>Whose Cyberspace.</b> A cell's room stands in its plot owner's: AE2 makes the player who first runs the
 *       port with that cell the plot's owner, as the store is its first user's. An owner who has never been in
 *       Cyberspace (no floor yet) cannot capture; the port refuses as it does a cell of the wrong size.</li>
 *   <li><b>Where.</b> One bay a plot, sized by the plot, given once and kept.</li>
 *   <li><b>Players in the volume stay in their own world.</b> Spatial IO would carry them along; Cyberspace is only
 *       entered by the jack or the Virtual Machine, so the swap leaves every player where they are and, if blocks
 *       now stand where they stood, lifts them to the first open space above.</li>
 *   <li><b>Old captures.</b> A plot that already held a build in AE2's dimension before this change has no bay and
 *       stays there, so its build is not lost; every new capture goes to Cyberspace.</li>
 * </ul>
 */
public final class CyberSpatial {
    private CyberSpatial() {}

    /** The transition under way on this thread: whose Cyberspace it goes to. Set at its head, cleared at its end. */
    private static final ThreadLocal<UUID> OWNER = new ThreadLocal<>();
    /** The bay the transition's plot stands in, once its plot is known. */
    private static final ThreadLocal<CyberBays.Bay> BAY = new ThreadLocal<>();
    /** True while a swap into or out of Cyberspace runs: AE2 must not carry players along. */
    private static final ThreadLocal<Boolean> SWAPPING = ThreadLocal.withInitial(() -> false);

    /**
     * At the head of a cell's transition: decides whether it goes to Cyberspace. Returns false when it must be
     * refused (the owner has no floor, their rows are full, or the world has no Cyberspace); true lets AE2 go on,
     * to Cyberspace or, for an old capture, to AE2's own dimension.
     */
    public static boolean begin(ISpatialStorageCell cell, ItemStack stack, ServerLevel level, BlockPos min,
                                BlockPos max, int playerId) {
        end();
        MinecraftServer server = level.getServer();
        BlockPos size = new BlockPos(max.getX() - min.getX() - 1, max.getY() - min.getY() - 1, max.getZ() - min.getZ() - 1);
        CyberData data = CyberData.get(server);
        SpatialStoragePlot plot = SpatialStoragePlotManager.INSTANCE.getPlot(cell.getAllocatedPlotId(stack));
        if (plot != null) {
            if (data.bay(plot.getId()).isEmpty() && plot.getLastTransition() != null) return true; // an old capture
            if (!plot.getSize().equals(size)) return true; // AE2 refuses a cell of the wrong size itself
        }
        Optional<UUID> owner = profile(server, plot != null ? plot.getOwner() : playerId);
        if (owner.isEmpty() || server.getLevel(Cyberspace.DIMENSION) == null) return refuse("no owner or no Cyberspace");
        if (plot != null && data.bay(plot.getId()).isPresent()) {
            OWNER.set(owner.get());
            return true;
        }
        Optional<BlockPos> anchor = data.anchor(owner.get());
        if (anchor.isEmpty()) return refuse("the owner has no floor in Cyberspace yet");
        if (CyberBays.place(anchor.get(), data.baysOf(owner.get()), size).isEmpty()) return refuse("the owner's bays are full");
        OWNER.set(owner.get());
        return true;
    }

    /** The plot's corner: its bay's in Cyberspace when this transition goes there, else AE2's own. */
    public static BlockPos origin(SpatialStoragePlot plot, ServerLevel level, BlockPos theirs) {
        UUID owner = OWNER.get();
        if (owner == null) return theirs;
        Optional<CyberBays.Bay> bay = CyberData.get(level.getServer()).bayFor(plot.getId(), owner, plot.getSize());
        if (bay.isEmpty()) {
            // Checked at the head, so this is only a size AE2 changed under us: AE2's own place is the safe one.
            OWNER.remove();
            return theirs;
        }
        BAY.set(bay.get());
        return bay.get().origin();
    }

    /** The level the plot stands in for this transition: Cyberspace once a bay is set, else AE2's own. */
    public static ServerLevel target(ServerLevel theirs) {
        if (BAY.get() == null) return theirs;
        ServerLevel cyber = theirs.getServer().getLevel(Cyberspace.DIMENSION);
        return cyber == null ? theirs : cyber;
    }

    /** Whether a swap into or out of Cyberspace is running on this thread. */
    public static boolean swapping() {
        return SWAPPING.get();
    }

    /** Players in either volume, before a swap: they stay in their own world and are lifted clear after it. */
    public static List<ServerPlayer> before(ServerLevel from, AABB fromBox, ServerLevel to, AABB toBox) {
        SWAPPING.set(BAY.get() != null);
        if (!SWAPPING.get()) return List.of();
        List<ServerPlayer> standing = new ArrayList<>(from.getEntitiesOfClass(ServerPlayer.class, fromBox));
        standing.addAll(to.getEntitiesOfClass(ServerPlayer.class, toBox));
        return standing;
    }

    /** After a swap: every player it left inside blocks goes up to the first open space above. */
    public static void after(List<ServerPlayer> standing) {
        SWAPPING.set(false);
        for (ServerPlayer p : standing) lift(p);
    }

    /** Clears the transition's state, whatever became of it. */
    public static void end() {
        OWNER.remove();
        BAY.remove();
        SWAPPING.set(false);
    }

    /** Whether AE2 may carry this entity in the swap: players never go between their world and Cyberspace by it. */
    public static boolean carried(Entity e) {
        return !(swapping() && e instanceof ServerPlayer);
    }

    private static void lift(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (level.noCollision(p)) return;
        for (int up = 1; up <= CyberBays.MAX_SIDE + 2 && p.getY() + up < level.getMaxBuildHeight(); up++) {
            AABB moved = p.getBoundingBox().move(0, up, 0);
            if (level.noCollision(p, moved)) {
                p.teleportTo(p.getX(), Math.floor(p.getY()) + up, p.getZ());
                return;
            }
        }
    }

    private static Optional<UUID> profile(MinecraftServer server, int playerId) {
        IPlayerRegistry registry = playerId < 0 ? null : IPlayerRegistry.getMapping(server);
        return registry == null ? Optional.empty() : Optional.ofNullable(registry.getProfileId(playerId));
    }

    private static boolean refuse(String why) {
        end();
        ExileCore.LOGGER.info("Spatial IO refused: {}", why);
        return false;
    }
}
