package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * When each player last crouched, stood up and broke into a sprint, in server ticks: the timing perks that ask for a
 * move made "just before" something (#3461: Duck, Set Your Feet, Off the Blocks, Duck Dive) read it here instead of
 * each keeping its own map. A general mechanism: any verb that needs a stance's edge, not only its state, can ask.
 */
public final class Stance {
    /** One player's last edges; -1 when never seen. */
    private static final class Edges {
        boolean crouching, sprinting;
        long crouchedAt = -1, stoodAt = -1, sprintedAt = -1, lastCrouchTicks;
        Vec3 crouchedFrom = Vec3.ZERO, stoodAtPos = Vec3.ZERO;
    }

    private static final Map<UUID, Edges> EDGES = new ConcurrentHashMap<>();

    private Stance() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Stance::onTick);
        NeoForge.EVENT_BUS.addListener(Stance::onLogout);
    }

    /** Whether {@code p} went down into a crouch no more than {@code ticks} ago and is still crouching. */
    public static boolean crouchedWithin(Player p, int ticks) {
        Edges e = EDGES.get(p.getUUID());
        return e != null && e.crouching && e.crouchedAt >= 0 && p.level().getGameTime() - e.crouchedAt <= ticks;
    }

    /** Whether {@code p} stood up out of a crouch no more than {@code ticks} ago. */
    public static boolean stoodWithin(Player p, int ticks) {
        Edges e = EDGES.get(p.getUUID());
        return e != null && e.stoodAt >= 0 && p.level().getGameTime() - e.stoodAt <= ticks;
    }

    /** Ticks {@code p} has crouched without a break, or 0 when not crouching. */
    public static long crouchingFor(Player p) {
        Edges e = EDGES.get(p.getUUID());
        return e == null || !e.crouching || e.crouchedAt < 0 ? 0 : p.level().getGameTime() - e.crouchedAt;
    }

    /** The game tick {@code p}'s current or last crouch began, or -1. */
    public static long crouchStartedAt(Player p) {
        Edges e = EDGES.get(p.getUUID());
        return e == null ? -1 : e.crouchedAt;
    }

    /** Whether {@code p} stood up out of a crouch this tick. */
    public static boolean stoodNow(Player p) {
        Edges e = EDGES.get(p.getUUID());
        return e != null && e.stoodAt == p.level().getGameTime();
    }

    /** How far {@code p} moved over the ground during the crouch just ended (Pace Count), and for how many ticks. */
    public static double lastCrouchDistance(Player p) {
        Edges e = EDGES.get(p.getUUID());
        return e == null ? 0 : Math.hypot(e.stoodAtPos.x - e.crouchedFrom.x, e.stoodAtPos.z - e.crouchedFrom.z);
    }

    public static long lastCrouchTicks(Player p) {
        Edges e = EDGES.get(p.getUUID());
        return e == null ? 0 : e.lastCrouchTicks;
    }

    /** Whether {@code p} broke into a sprint this tick (the tick the edge was seen). */
    public static boolean sprintStartedNow(Player p) {
        Edges e = EDGES.get(p.getUUID());
        return e != null && e.sprintedAt == p.level().getGameTime();
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Edges e = EDGES.computeIfAbsent(p.getUUID(), k -> new Edges());
        long now = p.level().getGameTime();
        boolean crouching = p.isShiftKeyDown(), sprinting = p.isSprinting();
        if (sliding(p) && (now>=SLIDES.get(p) || p.isPassenger() || p.isInWater() || p.horizontalCollision || !p.isAlive())) {
            SLIDES.remove(p);
            if (p.getForcedPose()==net.minecraft.world.entity.Pose.SWIMMING) p.setForcedPose(null);
            FightSync.send(p,false);
        }
        if (crouching && !e.crouching) {
            if (e.sprinting && p.onGround() && !p.isPassenger() && !p.isInWater() && p.getForcedPose()==null
                    && MovePerks.fit(p)) slide(p);
            e.crouchedAt = now;
            e.crouchedFrom = p.position();
        }
        if (!crouching && e.crouching) {
            e.stoodAt = now;
            e.stoodAtPos = p.position();
            e.lastCrouchTicks = now - e.crouchedAt;
        }
        if (sprinting && !e.sprinting) e.sprintedAt = now;
        e.crouching = crouching;
        e.sprinting = sprinting;
    }

    private static final Map<ServerPlayer,Long> SLIDES = new java.util.WeakHashMap<>();

    static boolean sliding(ServerPlayer p) { return SLIDES.containsKey(p); }

    private static void slide(ServerPlayer p) {
        var direction=p.getKnownMovement().multiply(1,0,1);
        if (direction.lengthSqr()<.001) return;
        if (!ExileSkills.has(p, "sprinting.slide")
                && !com.cybersicilian.exile_core.stamina.Stamina.trySpend(p, 6)) return;
        SLIDES.put(p,p.level().getGameTime()+12);
        p.setForcedPose(net.minecraft.world.entity.Pose.SWIMMING);
        p.setPose(net.minecraft.world.entity.Pose.SWIMMING);
        PerkAction.push(p,direction.normalize().scale(.58));
        FightSync.send(p,false);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        EDGES.remove(event.getEntity().getUUID());
    }
}
