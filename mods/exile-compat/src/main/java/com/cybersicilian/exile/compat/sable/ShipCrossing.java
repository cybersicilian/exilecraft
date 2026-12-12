package com.cybersicilian.exile.compat.sable;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector2i;
import org.joml.Vector3d;

/**
 * Airships fly through the cloud deck (Ian, 2026-12-11, #1607; docs/welkin.md). A Sable sub-level is not an entity, so
 * Exile Wilderness' {@code SkyCrossing} can't carry it. A ship whose pose rises to {@link #CROSS_UP} in the overworld
 * moves whole into the Welkin, and one that sinks below {@link #CROSS_DOWN} there comes back, at the same x, y and z,
 * with its speed and the players aboard. The move is Sable's own {@code /sable clone}: the plot saved, a new sub-level
 * allocated in the far level, the plot loaded into it, the old one removed. The Welkin holds nothing under its floor
 * (y 272), and a plot's sections are saved by index, so the ship's blocks land 336 higher in the Welkin's plot
 * ({@link PlotShift}); the rotation point moves with them, so the ship stays where it was in the world. A ship built
 * high in the Welkin whose plot reaches past the overworld's top section stays up.
 *
 * <p>Players aboard carry the scoreboard tag {@link #ABOARD} near the deck, which {@code SkyCrossing} reads to leave
 * them to the ship (exile-compat doesn't depend on Exile Wilderness, so the tag and the heights are mirrored here).
 */
public final class ShipCrossing {
    /** Mirrors {@code SkyCrossing.ABOARD}. */
    public static final String ABOARD = "exile_wilderness.aboard";
    /** Mirror {@code Welkin.CROSS_UP}, {@code CROSS_DOWN}, {@code FOG_BELOW} and {@code FOG_ABOVE}. */
    static final int CROSS_UP = 293, CROSS_DOWN = 290, NEAR_BELOW = 240, NEAR_ABOVE = 330;
    static final ResourceKey<Level> WELKIN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "welkin"));
    /** Ticks a player stays tagged after their ship crossed, while the far side's sub-level starts tracking them. */
    private static final int GRACE = 40;
    private static final Map<UUID, Long> CARRIED = new HashMap<>();

    private ShipCrossing() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(ShipCrossing::onServerTick);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        ServerLevel overworld = server.getLevel(Level.OVERWORLD), welkin = server.getLevel(WELKIN);
        if (overworld == null || welkin == null) return;
        tagRiders(overworld);
        tagRiders(welkin);
        crossAll(overworld, welkin);
        crossAll(welkin, overworld);
    }

    private static void crossAll(ServerLevel from, ServerLevel to) {
        ServerSubLevelContainer c = SubLevelContainer.getContainer(from);
        if (c == null) return;
        List<ServerSubLevel> going = new ArrayList<>();
        for (ServerSubLevel s : c.getAllSubLevels()) {
            if (!s.isRemoved() && goes(from.dimension(), s.logicalPose().position().y())) going.add(s);
        }
        for (ServerSubLevel s : going) cross(s, to);
    }

    /** Whether a ship at height {@code y} in {@code here} crosses the deck. */
    static boolean goes(ResourceKey<Level> here, double y) {
        return here == Level.OVERWORLD ? y >= CROSS_UP : here == WELKIN && y < CROSS_DOWN;
    }

    /** Moves {@code ship} whole into {@code to}; the ship there, or null when it stays (its plot doesn't fit). */
    public static @Nullable ServerSubLevel cross(ServerSubLevel ship, ServerLevel to) {
        ServerLevel from = ship.getLevel();
        ServerSubLevelContainer fromC = SubLevelContainer.getContainer(from), toC = SubLevelContainer.getContainer(to);
        if (fromC == null || toC == null) return null;
        CompoundTag plot = ship.getPlot().save();
        if (!PlotShift.fits(plot, to.getSectionsCount())) return null;

        List<ServerPlayer> riders = new ArrayList<>();
        for (ServerPlayer p : from.players()) {
            if (SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(p) == ship) riders.add(p);
        }
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        Vector3d linear = body != null && body.isValid() ? body.getLinearVelocity(new Vector3d()) : new Vector3d();
        Vector3d angular = body != null && body.isValid() ? body.getAngularVelocity(new Vector3d()) : new Vector3d();

        Pose3d old = ship.logicalPose();
        Pose3d pose = new Pose3d(new Vector3d(old.position()), new Quaterniond(old.orientation()),
                new Vector3d(old.rotationPoint()), new Vector3d(old.scale()));
        ServerSubLevel moved = (ServerSubLevel) toC.allocateNewSubLevel(pose);
        // The same local chunk sits at another place in each level's plot grid; the floors differ by dy.
        ChunkPos a = ship.getPlot().toGlobal(new ChunkPos(0, 0)), b = moved.getPlot().toGlobal(new ChunkPos(0, 0));
        int dx = b.getMinBlockX() - a.getMinBlockX(), dz = b.getMinBlockZ() - a.getMinBlockZ();
        int dy = to.getMinBuildHeight() - from.getMinBuildHeight();
        PlotShift.shift(plot, dx, dy, dz);
        moved.logicalPose().rotationPoint().add(dx, dy, dz);
        moved.getPlot().load(plot);
        moved.updateLastPose();
        if (ship.getName() != null) moved.setName(ship.getName());

        ServerLevelPlot gone = ship.getPlot();
        Vector2i origin = fromC.getOrigin();
        fromC.removeSubLevel(gone.plotPos.x - origin.x, gone.plotPos.z - origin.y, SubLevelRemovalReason.REMOVED);

        RigidBodyHandle now = RigidBodyHandle.of(moved);
        if (now != null && now.isValid()) now.addLinearAndAngularVelocity(linear, angular);
        long until = to.getGameTime() + GRACE;
        for (ServerPlayer p : riders) {
            Vec3 v = p.getDeltaMovement();
            p.teleportTo(to, p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
            p.setDeltaMovement(v);
            p.addTag(ABOARD);
            CARRIED.put(p.getUUID(), until);
        }
        return moved;
    }

    /** Near the deck, a player aboard a ship carries {@link #ABOARD}; anywhere else, or off the ship, they don't. */
    private static void tagRiders(ServerLevel level) {
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            boolean near = p.getY() >= NEAR_BELOW && p.getY() <= NEAR_ABOVE;
            Long until = CARRIED.get(p.getUUID());
            boolean grace = until != null && now <= until;
            if (until != null && !grace) CARRIED.remove(p.getUUID());
            if (grace || near && SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(p) != null) p.addTag(ABOARD);
            else p.removeTag(ABOARD);
        }
    }
}
