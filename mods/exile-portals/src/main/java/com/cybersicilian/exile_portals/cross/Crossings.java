package com.cybersicilian.exile_portals.cross;

import com.cybersicilian.exile_core.compat.portals.PortalGates;
import com.cybersicilian.exile_portals.net.Payloads;
import com.cybersicilian.exile_portals.window.TurnMath;
import com.cybersicilian.exile_portals.window.Window;
import com.cybersicilian.exile_portals.window.Windows;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Crossing. A player crosses when their eyes pass front to back through a window; anything else crosses when its
 * position does (items and mobs, by plain teleport: no cross-dimension tracking). Speed and heading come out turned by
 * the window's {@code Turn}. The server does not simulate a player's motion, so the speed kept is the last tick's move.
 */
public final class Crossings {
    /** A move longer than this in one tick is a teleport, not a crossing. */
    static final double MAX_STEP = 4.0;
    /** Slack round the hole for a player's eye, whose body is 0.6 wide. */
    static final double EYE_MARGIN = 0.3;

    private Crossings() {
    }

    /** Where, how fast and facing which way something comes out. */
    public record Arrival(Vec3 pos, Vec3 velocity, float yaw, float pitch) {
    }

    /** The arrival of something at {@code pos} (feet) moving at {@code velocity}, facing {@code yaw}, {@code pitch}. */
    public static Arrival arrival(Window w, Vec3 pos, Vec3 velocity, float yaw, float pitch) {
        return new Arrival(w.toFar(pos), TurnMath.apply(w.turn(), velocity), TurnMath.yaw(w.turn(), yaw),
                TurnMath.pitch(w.turn(), pitch));
    }

    /** Server tick: players by their eyes, and everything else by position, through every window in their level. */
    public static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Windows windows = Windows.get(level);
            if (windows.all().isEmpty()) continue;
            for (Window w : windows.all()) {
                if (!w.crosses()) continue;
                // Crossing dimensions removes the player from this level's player list during this loop.
                for (ServerPlayer p : List.copyOf(level.players())) {
                    if (p.isSpectator()) continue;
                    Vec3 eye = p.getEyePosition(), last = new Vec3(p.xo, p.yo + p.getEyeHeight(), p.zo);
                    if (eye.distanceToSqr(last) > MAX_STEP * MAX_STEP || !w.passes(last, eye, EYE_MARGIN)) continue;
                    cross(server, w, p, eye.subtract(last));
                }
                if (!level.isLoaded(net.minecraft.core.BlockPos.containing(w.center()))) continue;
                AABB zone = new AABB(w.center(), w.center()).inflate(w.width() / 2 + 1, w.height() / 2 + 1, w.width() / 2 + 1)
                        .inflate(3);
                for (Entity e : level.getEntitiesOfClass(Entity.class, zone, x -> !(x instanceof Player) && !x.isPassenger())) {
                    Vec3 a = new Vec3(e.xo, e.yo, e.zo), b = e.position();
                    if (a.distanceToSqr(b) <= MAX_STEP * MAX_STEP && w.passes(a, b, 0)) {
                        cross(server, w, e, e.getDeltaMovement());
                    }
                }
            }
        }
    }

    /** Moves {@code e} through {@code w} now, running the window's arrival commands for it. */
    public static void cross(MinecraftServer server, Window w, Entity e, Vec3 velocity) {
        // The Descent's reverse face is only a view, including for direct callers and loose items.
        if (!w.crosses()) return;
        if (e instanceof ServerPlayer player) {
            if (player.isSpectator()) return;
            if (!PortalGates.allows(w.tag(), player)) {
                player.connection.teleport(player.xo, player.yo, player.zo, player.getYRot(), player.getXRot());
                return;
            }
        }
        ServerLevel far = server.getLevel(w.farLevel());
        if (far == null) return;
        Arrival to = arrival(w, e.position(), velocity, e.getYRot(), e.getXRot());
        if (e instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p, new Payloads.Cross(w.id()));
        Entity moved = e;
        if (far == e.level()) {
            if (e instanceof ServerPlayer p) p.connection.teleport(to.pos().x, to.pos().y, to.pos().z, to.yaw(), to.pitch());
            else e.moveTo(to.pos().x, to.pos().y, to.pos().z, to.yaw(), to.pitch());
        } else {
            moved = e.changeDimension(new DimensionTransition(far, to.pos(), to.velocity(), to.yaw(), to.pitch(),
                    DimensionTransition.DO_NOTHING));
        }
        if (moved == null) return;
        moved.setDeltaMovement(to.velocity());
        moved.hurtMarked = true;
        if (moved instanceof ServerPlayer p) p.connection.send(new ClientboundSetEntityMotionPacket(p));
        for (String cmd : w.onArrive()) {
            server.getCommands().performPrefixedCommand(moved.createCommandSourceStack().withSuppressedOutput()
                    .withPermission(2), cmd);
        }
    }
}
