package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A tooth off the Escapement's wheel ({@code escapement_tooth}; docs/bosses/16-escapement.md § Attacks, #3103), rolled
 * out in its Tooth Fan: its own model ({@link BossShot}), turning end over end. It flies straight along its aim at
 * {@link #SPEED} blocks a tick (no gravity) for {@link #RANGE} blocks, then rings and is gone. The plan's fan is 2.6
 * blocks a gap at 10 out. One release hurts a player once: a player struck by one tooth of a volley is passed by the
 * rest ({@link #STRUCK}).
 */
public class EscapementTooth extends BossShot {
    static final double SPEED = 0.6, RANGE = 22.0;
    private static final float ORPHAN_DAMAGE = 8.0F;
    /** Who each live volley has struck. Server only; a volley's entry goes with its last tooth's tick (cleared at 400). */
    private static final java.util.Map<UUID, Set<UUID>> STRUCK = new java.util.concurrent.ConcurrentHashMap<>();

    private @Nullable UUID volley;
    private float weight = EscapementAttacks.TOOTH;

    public EscapementTooth(EntityType<? extends EscapementTooth> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    private EscapementTooth(Level level, EscapementEntity owner) {
        super(FrontierRegistries.ESCAPEMENT_TOOTH.get(), owner, level);
        setNoGravity(true);
    }

    static EscapementTooth roll(ServerLevel level, EscapementEntity owner, Vec3 from, Vec3 dir, UUID volley, float weight) {
        EscapementTooth tooth = new EscapementTooth(level, owner);
        tooth.volley = volley;
        tooth.weight = weight;
        tooth.setPos(from.x, from.y, from.z);
        tooth.setDeltaMovement(dir.normalize().scale(SPEED));
        level.addFreshEntity(tooth);
        if (STRUCK.size() > 400) STRUCK.clear();
        return tooth;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && tickCount > RANGE / SPEED) {
            server.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), getX(), getY(), getZ(), 4, 0.1, 0.1, 0.1, 0.05);
            discard();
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
        if (!(level() instanceof ServerLevel server)) return;
        if (hit instanceof EntityHitResult e && e.getEntity() instanceof Player p) {
            boolean first = volley == null || STRUCK.computeIfAbsent(volley, v -> new HashSet<>()).add(p.getUUID());
            if (getOwner() instanceof EscapementEntity clock) {
                if (first) clock.strike(p, EscapementEntity.Blow.TOOTH, weight, 0.0);
            } else if (first) {
                p.hurt(BossDamage.shot(this, getOwner(), "escapement_tooth"), ORPHAN_DAMAGE);
            }
        }
        Vec3 at = hit.getLocation();
        server.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.12);
        server.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.CHAIN_BREAK,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.5F, 1.4F);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Weight", weight);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        weight = tag.contains("Weight") ? tag.getFloat("Weight") : EscapementAttacks.TOOTH;
    }
}
