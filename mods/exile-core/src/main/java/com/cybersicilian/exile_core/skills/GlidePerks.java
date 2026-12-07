package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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
 *   <li><b>Slipstream</b>: gliding within 6 blocks behind a party member, your wings take no wear.</li>
 * </ul>
 */
public final class GlidePerks {
    public static final String BARREL_ROLL = "gliding.barrel_roll", STRAFE = "gliding.strafe", DIVE_BOMB = "gliding.dive_bomb",
            SLIPSTREAM = "gliding.slipstream";
    static final int ROLL = 20, ROLL_EVERY = 60;
    static final double DIVE_PITCH = 45, DIVE_REACH = 96, SLIP_REACH = 6;
    /** Slipstream: the wear each glider's chest piece had last tick. */
    private static final Map<UUID, Integer> WEAR = new ConcurrentHashMap<>();

    /** Barrel Roll: game time each roll lasts until; whether the glider was crouched last tick. */
    private static final Map<UUID, Long> ROLLING = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> CROUCHED = new ConcurrentHashMap<>();

    private GlidePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GlidePerks::onTick);
        NeoForge.EVENT_BUS.addListener(GlidePerks::onImpact);
        NeoForge.EVENT_BUS.addListener(GlidePerks::onToss);
    }

    /** Whether this shooter's shot should fly true (Strafe). */
    public static boolean strafing(ServerPlayer p) { return p.isFallFlying() && ExileSkills.has(p, STRAFE); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        slipstream(p);
        boolean crouched = p.isShiftKeyDown(), was = Boolean.TRUE.equals(CROUCHED.put(p.getUUID(), crouched));
        if (!crouched || was || !p.isFallFlying() || !NicheActs.real(p) || !ExileSkills.has(p, BARREL_ROLL)
                || !NicheActs.rationed(p, "barrel_roll", ROLL_EVERY)) return;
        ROLLING.put(p.getUUID(), p.level().getGameTime() + ROLL);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer p
                && p.level().getGameTime() < ROLLING.getOrDefault(p.getUUID(), 0L)) e.setCanceled(true);
    }

    /** Slipstream: wear the wings took this tick is undone while a party member glides just ahead. */
    private static void slipstream(ServerPlayer p) {
        ItemStack wings = p.getItemBySlot(EquipmentSlot.CHEST);
        if (!p.isFallFlying() || !wings.isDamageableItem()) {
            WEAR.remove(p.getUUID());
            return;
        }
        Integer was = WEAR.put(p.getUUID(), wings.getDamageValue());
        if (was == null || wings.getDamageValue() <= was || !ExileSkills.has(p, SLIPSTREAM) || !NicheActs.real(p)) return;
        Vec3 ahead = p.getDeltaMovement().normalize();
        boolean drafting = !p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(SLIP_REACH),
                o -> o != p && o.isFallFlying() && SentinelPerks.ally(p, o) && o.position().subtract(p.position()).dot(ahead) > 0).isEmpty();
        if (drafting) {
            wings.setDamageValue(was);
            WEAR.put(p.getUUID(), was);
        }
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
