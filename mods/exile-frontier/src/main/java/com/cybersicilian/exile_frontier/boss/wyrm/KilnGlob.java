package com.cybersicilian.exile_frontier.boss.wyrm;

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
 * A glob of white-hot kiln glass from the Crucible Wyrm's throat ({@code kiln_glob}; docs/bosses/17-crucible-wyrm.md §
 * Phase 1, the Glass Spit, #3104): its own model ({@link BossShot}), tumbling as it flies. It is lobbed to land on its
 * mark in {@link #FLIGHT} ticks under {@link #GRAVITY}, so a player sees the arc and strafes; where it lands it leaves a
 * 2×2 puddle of hot glass ({@link WyrmAttacks#puddle}). One spit hurts a player once ({@link #STRUCK}).
 */
public class KilnGlob extends BossShot {
    static final double GRAVITY = 0.04;
    static final int FLIGHT = 24;
    private static final float ORPHAN_DAMAGE = 6.0F;
    private static final java.util.Map<UUID, Set<UUID>> STRUCK = new java.util.concurrent.ConcurrentHashMap<>();

    private @Nullable UUID volley;
    private float weight = WyrmAttacks.GLOB;

    public KilnGlob(EntityType<? extends KilnGlob> type, Level level) {
        super(type, level);
    }

    private KilnGlob(Level level, CrucibleWyrmEntity owner) {
        super(FrontierRegistries.KILN_GLOB.get(), owner, level);
    }

    /** Lobs a glob from {@code from} to come down on {@code to} in {@link #FLIGHT} ticks. */
    static KilnGlob lob(ServerLevel level, CrucibleWyrmEntity owner, Vec3 from, Vec3 to, UUID volley, float weight) {
        KilnGlob glob = new KilnGlob(level, owner);
        glob.volley = volley;
        glob.weight = weight;
        glob.setPos(from.x, from.y, from.z);
        Vec3 d = to.subtract(from);
        double t = FLIGHT;
        glob.setDeltaMovement(d.x / t, d.y / t + 0.5 * GRAVITY * t, d.z / t);
        level.addFreshEntity(glob);
        if (STRUCK.size() > 400) STRUCK.clear();
        return glob;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (tickCount % 2 == 0) server.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.0);
            if (tickCount > FLIGHT * 3) discard();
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
            if (getOwner() instanceof CrucibleWyrmEntity wyrm) {
                if (first) wyrm.strike(p, CrucibleWyrmEntity.Blow.GLOB, weight, 0.0);
            } else if (first) {
                p.hurt(BossDamage.shot(this, getOwner(), "crucible_wyrm_glob"), ORPHAN_DAMAGE);
            }
        }
        Vec3 at = hit.getLocation();
        if (getOwner() instanceof CrucibleWyrmEntity wyrm) wyrm.attacks().puddle(at);
        server.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), at.x, at.y + 0.1, at.z, 14, 0.5, 0.1, 0.5, 0.12);
        server.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.LAVA_EXTINGUISH,
                net.minecraft.sounds.SoundSource.HOSTILE, 1.2F, 1.4F);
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
        weight = tag.contains("Weight") ? tag.getFloat("Weight") : WyrmAttacks.GLOB;
    }
}
