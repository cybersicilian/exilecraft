package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Crown Bolt ({@code crown_bolt}; docs/bosses/29-dread-queen.md § Attacks): a dark shard ringed by a spinning
 * circlet of crown points, loosed from the skull on her staff straight at where its mark stood. It flies fast but
 * straight, so a step aside is enough, and any blow strikes it out of the air. It fades after {@link #LIFE} ticks. Its
 * own model ({@link BossShot}, {@code tools/textures/boss_drafts/crown_bolt_rig.py}).
 */
public class CrownBolt extends BossShot {
    static final int LIFE = 60;
    static final double SPEED = 0.9;
    /** Its blow if its Queen is gone (unloaded). */
    private static final float ORPHAN_DAMAGE = 9.0F;

    public CrownBolt(EntityType<? extends CrownBolt> type, Level level) {
        super(type, level);
    }

    private CrownBolt(Level level, DreadQueenEntity owner) {
        super(FrontierRegistries.CROWN_BOLT.get(), owner, level);
    }

    static CrownBolt loose(ServerLevel level, DreadQueenEntity owner, Vec3 from, LivingEntity mark) {
        CrownBolt bolt = new CrownBolt(level, owner);
        bolt.setPos(from.x, from.y, from.z);
        bolt.setDeltaMovement(mark.getEyePosition().subtract(from).normalize().scale(SPEED));
        level.addFreshEntity(bolt);
        return bolt;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            server.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.0);
            if (tickCount > LIFE) fade(server);
        }
    }

    /** Any blow strikes it out of the air. */
    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (level() instanceof ServerLevel server) fade(server);
        return true;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner)) && !(target instanceof CrownBolt)
                && !(target instanceof DreadRiderEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel) || !(hit.getEntity() instanceof Player p)) return;
        Vec3 away = p.position().subtract(position());
        if (getOwner() instanceof DreadQueenEntity queen) {
            queen.strike(p, DreadQueenEntity.Blow.CROWN_BOLT, DreadQueenAttacks.BOLT, away, 0.4);
        } else {
            p.hurt(BossDamage.shot(this, getOwner(), "dread_queen_crown_bolt"), ORPHAN_DAMAGE);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) fade(server);
    }

    private void fade(ServerLevel level) {
        level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), getX(), getY(), getZ(), 12, 0.15, 0.15, 0.15, 0.04);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.2F, 0.6F);
        discard();
    }
}
