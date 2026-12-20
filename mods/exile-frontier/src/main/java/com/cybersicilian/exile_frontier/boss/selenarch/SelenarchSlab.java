package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Regolith Toss's slab ({@code selenarch_slab}; docs/bosses/26-selenarch.md § Attacks): a slab of anorthosite the
 * Selenarch scoops on its horns and flings onto a marked circle. It comes down where it was aimed after a fixed flight,
 * and whoever stands within {@link SelenarchAttacks#TOSS_RADIUS} takes the toss's blow and is thrown out, while its
 * dust falls in clean parabolas, as there is no air to hold it. Its own model ({@link BossShot}).
 */
public class SelenarchSlab extends BossShot {
    /** Its blow if its ram is gone (unloaded): about the toss's share of an on-band player's health. */
    private static final float ORPHAN_DAMAGE = 12.0F;
    private static final int LIFE = 120;

    public SelenarchSlab(EntityType<? extends SelenarchSlab> type, Level level) {
        super(type, level);
    }

    private SelenarchSlab(Level level, SelenarchEntity owner) {
        super(FrontierRegistries.SELENARCH_SLAB.get(), owner, level);
    }

    /**
     * Flings a slab from {@code from} to come down on {@code at} after about {@code ticks} ticks: its throw worked out
     * for the projectile's gravity and drag (as the Matriarch's globs are).
     */
    static SelenarchSlab lob(ServerLevel level, SelenarchEntity owner, Vec3 from, Vec3 at, int ticks) {
        SelenarchSlab slab = new SelenarchSlab(level, owner);
        slab.setPos(from.x, from.y, from.z);
        Vec3 to = at.subtract(from);
        double t = Math.max(8.0, ticks);
        double drag = 1.0 + 0.005 * t; // drag takes about this much off the way across
        double g = slab.getDefaultGravity();
        slab.setDeltaMovement(to.x / t * drag, to.y / t + 0.5 * g * t, to.z / t * drag);
        level.addFreshEntity(slab);
        return slab;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > LIFE) discard();
    }

    /** Passes its ram, hitboxes and all. */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 at = hit.getLocation();
        double r = SelenarchAttacks.TOSS_RADIUS;
        for (Player p : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(r + 1.0, 3.0, r + 1.0),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            Vec3 out = p.position().subtract(at);
            if (out.x * out.x + out.z * out.z > r * r) continue;
            if (getOwner() instanceof SelenarchEntity ram) {
                ram.strike(p, SelenarchEntity.Blow.TOSS, SelenarchAttacks.TOSS, out, 0.8);
            } else {
                p.hurt(BossDamage.shot(this, getOwner(), "selenarch_toss"), ORPHAN_DAMAGE);
            }
        }
        server.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), at.x, at.y + 0.2, at.z, 40, r * 0.4, 0.1, r * 0.4,
                0.25);
        SelenarchRig.sound(server, at, SelenarchRig.S_LAND, 2.0F, 1.3F);
        discard();
    }
}
