package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Gliding's perks (#2421), while gliding on wings:
 * <ul>
 *   <li><b>Barrel Roll</b>: crouch mid-glide to roll: for a second no projectile touches you; once every three
 *       seconds.</li>
 *   <li><b>Strafe</b>: what you shoot or throw while gliding flies true ({@code combat/RangedAim} asks).</li>
 * </ul>
 */
public final class GlidePerks {
    public static final String BARREL_ROLL = "gliding.barrel_roll", STRAFE = "gliding.strafe";
    static final int ROLL = 20, ROLL_EVERY = 60;

    /** Barrel Roll: game time each roll lasts until; whether the glider was crouched last tick. */
    private static final Map<UUID, Long> ROLLING = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> CROUCHED = new ConcurrentHashMap<>();

    private GlidePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GlidePerks::onTick);
        NeoForge.EVENT_BUS.addListener(GlidePerks::onImpact);
    }

    /** Whether this shooter's shot should fly true (Strafe). */
    public static boolean strafing(ServerPlayer p) { return p.isFallFlying() && ExileSkills.has(p, STRAFE); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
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
}
