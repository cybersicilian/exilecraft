package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Gliding's perks (#2421), while gliding on wings:
 * <ul>
 *   <li><b>Barrel Roll</b>: crouch mid-glide to roll: for a second no projectile touches you; once every three
 *       seconds.</li>
 *   <li><b>Strafe</b>: what you shoot or throw while gliding flies true ({@code combat/RangedAim} asks).</li>
 *   <li><b>Dive Bomb</b>: in a dive steeper than 45 degrees, an item you drop lands on the block you look at, up to
 *       96 blocks away.</li>
 *   <li><b>Slipstream</b>: gliding within 6 blocks behind a party member, no flight wear or stamina cost.</li>
 * </ul>
 */
public final class GlidePerks {
    public static final String BARREL_ROLL = "gliding.barrel_roll", STRAFE = "gliding.strafe", DIVE_BOMB = "gliding.dive_bomb",
            SLIPSTREAM = "gliding.slipstream";
    static final int ROLL = 20, ROLL_EVERY = 60;
    static final double DIVE_PITCH = 45, DIVE_REACH = 96, SLIP_REACH = 6;
    private static java.util.function.Predicate<ServerPlayer> canopy = p -> false;

    public static void gliders(java.util.function.Predicate<ServerPlayer> provider) { canopy = provider; }
    public static boolean gliding(ServerPlayer p) { return p.isFallFlying() || canopy.test(p); }

    /** Barrel Roll: game time each roll lasts until; whether the glider was crouched last tick. */
    private static final Map<UUID, Long> ROLLING = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> CROUCHED = new ConcurrentHashMap<>();

    private static final java.util.Set<ServerPlayer> AIMING = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private GlidePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GlidePerks::onTick);
        NeoForge.EVENT_BUS.addListener(GlidePerks::onImpact);
        NeoForge.EVENT_BUS.addListener(GlidePerks::onToss);
    }

    /** Whether this shooter's shot should fly true (Strafe). */
    public static boolean strafing(ServerPlayer p) { return ExileSkills.has(p, STRAFE) && gliding(p); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (strafing(p) ? AIMING.add(p) : AIMING.remove(p)) FightSync.send(p,false);
        boolean crouched = p.isShiftKeyDown(), was = Boolean.TRUE.equals(CROUCHED.put(p.getUUID(), crouched));
        if (!crouched || was || !gliding(p) || !NicheActs.real(p) || !ExileSkills.has(p, BARREL_ROLL)
                || !NicheActs.rationed(p, "barrel_roll", ROLL_EVERY)) return;
        ROLLING.put(p.getUUID(), p.level().getGameTime() + ROLL);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer p
                && p.level().getGameTime() < ROLLING.getOrDefault(p.getUUID(), 0L)) e.setCanceled(true);
    }

    /** Waive flight costs only. Switching chestplates or taking damage in flight must never repair gear. */
    public static boolean drafting(ServerPlayer p) {
        if (!ExileSkills.has(p,SLIPSTREAM) || !gliding(p) || !NicheActs.real(p)) return false;
        Vec3 direction = p.getKnownMovement();
        if (direction.lengthSqr()<1.e-6) direction = p.getLookAngle();
        for (var leader:p.serverLevel().players()) {
            if (leader==p || !leader.isAlive() || p.distanceToSqr(leader)>SLIP_REACH*SLIP_REACH
                    || !gliding(leader) || !SentinelPerks.ally(p,leader)) continue;
            Vec3 offset=leader.position().subtract(p.position());
            if (offset.dot(direction)>0 && offset.dot(leader.getKnownMovement())>=0 && p.hasLineOfSight(leader)) return true;
        }
        return false;
    }

    /** Dive Bomb: a drop in a steep dive goes straight to the block under the crosshair. */
    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !p.isFallFlying() || p.getXRot() < DIVE_PITCH
                || !ExileSkills.has(p, DIVE_BOMB) || !NicheActs.real(p)) return;
        Vec3 eye = p.getEyePosition();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(DIVE_REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        ItemEntity item = e.getEntity();
        Vec3 at = hit.getLocation().add(p.getLookAngle().scale(-0.3));
        item.setPos(at.x, at.y, at.z);
        item.setDeltaMovement(Vec3.ZERO);
    }
}
