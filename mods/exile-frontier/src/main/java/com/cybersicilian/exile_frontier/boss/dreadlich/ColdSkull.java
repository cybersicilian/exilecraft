package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Cold Skull ({@code cold_skull}; docs/bosses/28-dread-lich.md § Attacks): a small skull lit with grave fire that
 * leaves his lantern and drifts after its mark, turning a little each tick, slow enough to outwalk sideways. Any blow
 * strikes it out of the air (it is a target, not a wall), and it gutters out after {@link #LIFE} ticks. Its own model
 * ({@link BossShot}, {@code tools/textures/boss_drafts/cold_skull_rig.py}).
 */
public class ColdSkull extends BossShot {
    static final int LIFE = 80;
    /** Blocks a tick, and how much of its heading it turns toward its mark each tick. */
    static final double SPEED = 0.35, TURN = 0.08;
    /** Its blow if its Lich is gone (unloaded). */
    private static final float ORPHAN_DAMAGE = 8.0F;

    private @Nullable LivingEntity mark;

    public ColdSkull(EntityType<? extends ColdSkull> type, Level level) {
        super(type, level);
    }

    private ColdSkull(Level level, DreadLichEntity owner) {
        super(FrontierRegistries.COLD_SKULL.get(), owner, level);
    }

    static ColdSkull loose(ServerLevel level, DreadLichEntity owner, Vec3 from, LivingEntity mark) {
        ColdSkull skull = new ColdSkull(level, owner);
        skull.mark = mark;
        skull.setPos(from.x, from.y, from.z);
        skull.setDeltaMovement(mark.getEyePosition().subtract(from).normalize().scale(SPEED));
        level.addFreshEntity(skull);
        return skull;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        if (!level().isClientSide && mark != null && mark.isAlive()) {
            Vec3 want = mark.getEyePosition().subtract(position()).normalize().scale(SPEED);
            Vec3 now = getDeltaMovement();
            setDeltaMovement(now.add(want.subtract(now).scale(TURN)).normalize().scale(SPEED));
        }
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (tickCount % 2 == 0) {
                server.sendParticles(DreadLichRig.fx(DreadLichRig.P_FIRE), getX(), getY() + 0.2, getZ(), 1, 0.05, 0.05, 0.05, 0.0);
            }
            if (tickCount > LIFE) gutter(server);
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
        if (level() instanceof ServerLevel server) gutter(server);
        return true;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner)) && !(target instanceof ColdSkull);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel) || !(hit.getEntity() instanceof Player p)) return;
        Vec3 away = p.position().subtract(position());
        if (getOwner() instanceof DreadLichEntity lich) {
            lich.strike(p, DreadLichEntity.Blow.COLD_SKULL, DreadLichAttacks.SKULL, away, 0.3);
        } else {
            p.hurt(BossDamage.shot(this, getOwner(), "dread_lich_cold_skull"), ORPHAN_DAMAGE);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) gutter(server);
    }

    private void gutter(ServerLevel level) {
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_FIRE), getX(), getY() + 0.2, getZ(), 10, 0.15, 0.15, 0.15, 0.03);
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), getX(), getY() + 0.2, getZ(), 6, 0.1, 0.1, 0.1, 0.05);
        BossSound.play(level, position(), "entity.dread_lich.skull_break", 1.2F, 1.0F);
        discard();
    }
}
