package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A harrier bomb ({@code harrier_bomb}; docs/bosses/15-iron-harrier.md § Bomb Run, #3001): a finned iron bomb out of
 * the Iron Harrier's bay, its own model ({@link BossShot}, #2101). It is dropped to land on its circle in its fall's
 * ticks, the circle drawn under it the whole way, and bursts there: whoever stands within {@link #BURST} is hurt once.
 */
public class HarrierBomb extends BossShot {
    static final double GRAVITY = 0.06, BURST = 1.8;
    private static final float ORPHAN_DAMAGE = 8.0F;

    private float weight = HarrierMoves.BOMB;
    private int fall = HarrierMoves.FALL;

    public HarrierBomb(EntityType<? extends HarrierBomb> type, Level level) {
        super(type, level);
    }

    private HarrierBomb(Level level, IronHarrierEntity owner) {
        super(HarrierRegistry.HARRIER_BOMB.get(), owner, level);
    }

    /** Drops a bomb from {@code from} to come down on {@code to} in {@code fall} ticks. */
    static HarrierBomb drop(ServerLevel level, IronHarrierEntity owner, Vec3 from, Vec3 to, int fall, float weight) {
        HarrierBomb bomb = new HarrierBomb(level, owner);
        bomb.weight = weight;
        bomb.fall = fall;
        bomb.setPos(from.x, from.y, from.z);
        Vec3 d = to.subtract(from);
        double t = fall;
        bomb.setDeltaMovement(d.x / t, d.y / t + 0.5 * GRAVITY * t, d.z / t);
        level.addFreshEntity(bomb);
        return bomb;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (tickCount % 2 == 0) {
                server.sendParticles(HarrierRig.fx(HarrierRig.P_SMOKE), getX(), getY() + 0.3, getZ(), 1, 0.05, 0.05, 0.05, 0.0);
            }
            if (tickCount > fall * 4) burst(server, position());
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && target instanceof Player && (owner == null || !target.is(owner));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) burst(server, hit.getLocation());
    }

    private void burst(ServerLevel server, Vec3 at) {
        if (isRemoved()) return;
        for (Player p : server.getEntitiesOfClass(Player.class, getBoundingBox().move(at.subtract(position())).inflate(BURST + 0.5))) {
            if (p.position().distanceTo(at) > BURST + 1.0) continue;
            if (getOwner() instanceof IronHarrierEntity harrier) harrier.strike(p, IronHarrierEntity.Blow.BOMB, weight, 0.3, at);
            else p.hurt(BossDamage.shot(this, getOwner(), "iron_harrier_bomb"), ORPHAN_DAMAGE);
        }
        server.sendParticles(HarrierRig.fx(HarrierRig.P_FLAK), at.x, at.y + 0.4, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        server.sendParticles(HarrierRig.fx(HarrierRig.P_SMOKE), at.x, at.y + 0.3, at.z, 12, 0.6, 0.3, 0.6, 0.03);
        HarrierRig.sound(server, at, HarrierRig.S_BOMB, 3.0F, 1.0F);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Weight", weight);
        tag.putInt("Fall", fall);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        weight = tag.contains("Weight") ? tag.getFloat("Weight") : HarrierMoves.BOMB;
        fall = tag.contains("Fall") ? tag.getInt("Fall") : HarrierMoves.FALL;
    }
}
