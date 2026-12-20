package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossShot;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A gorge clod, the Sapper Leviathan's retch ({@code gorge_clod}; docs/bosses/13-sapper-leviathan.md § Retch, #2999):
 * chewed spoil glistening with carbide grit, its own model ({@link BossShot}, #2101). It is lobbed to land on its mark
 * in its flight's ticks, a dust circle of {@link #CIRCLE} under it the whole way, so a player sees it come and steps
 * off. Where it lands it leaves a 2 × 2 slick of bile for {@link #SLICK} ticks that slows whoever wades it
 * ({@code SapperLeviathanEntity.slick}). One volley
 * hurts a player once ({@link #STRUCK}).
 */
public class GorgeClod extends BossShot {
    static final double GRAVITY = 0.04, CIRCLE = 1.5;
    /** Ticks its bile slick lies, and how long a step in it slows. */
    static final int SLICK = 200, SLOWED = 30;
    private static final float ORPHAN_DAMAGE = 6.0F;
    private static final Map<UUID, Set<UUID>> STRUCK = new ConcurrentHashMap<>();

    private @Nullable UUID volley;
    private float weight = LeviathanChained.RETCH;
    private int flight = LeviathanChained.FLIGHT;

    public GorgeClod(EntityType<? extends GorgeClod> type, Level level) {
        super(type, level);
    }

    private GorgeClod(Level level, SapperLeviathanEntity owner) {
        super(LeviathanRegistry.GORGE_CLOD.get(), owner, level);
    }

    /** Lobs a clod from {@code from} to come down on {@code to} in {@code flight} ticks. */
    static GorgeClod lob(ServerLevel level, SapperLeviathanEntity owner, Vec3 from, Vec3 to, UUID volley, float weight, int flight) {
        GorgeClod clod = new GorgeClod(level, owner);
        clod.volley = volley;
        clod.weight = weight;
        clod.flight = flight;
        clod.setPos(from.x, from.y, from.z);
        Vec3 d = to.subtract(from);
        double t = flight;
        clod.setDeltaMovement(d.x / t, d.y / t + 0.5 * GRAVITY * t, d.z / t);
        level.addFreshEntity(clod);
        if (STRUCK.size() > 400) STRUCK.clear();
        return clod;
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
                server.sendParticles(LeviathanRig.fx(LeviathanRig.P_DUST), getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.0);
            }
            if (tickCount > flight * 3) discard();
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
            if (first && getOwner() instanceof SapperLeviathanEntity worm) {
                worm.strike(p, SapperLeviathanEntity.Blow.RETCH, weight, 0.0, null);
            } else if (first) {
                p.hurt(BossDamage.shot(this, getOwner(), "sapper_leviathan_retch"), ORPHAN_DAMAGE);
            }
        }
        Vec3 at = hit.getLocation();
        if (getOwner() instanceof SapperLeviathanEntity worm) worm.slick(at);
        server.sendParticles(LeviathanRig.fx(LeviathanRig.P_BILE), at.x, at.y + 0.1, at.z, 16, 0.6, 0.1, 0.6, 0.1);
        server.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), at.x, at.y + 0.2, at.z, 10, 0.4, 0.2, 0.4, 0.15);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.MUD_BREAK, SoundSource.HOSTILE, 1.4F, 0.7F);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Weight", weight);
        tag.putInt("Flight", flight);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        weight = tag.contains("Weight") ? tag.getFloat("Weight") : LeviathanChained.RETCH;
        flight = tag.contains("Flight") ? tag.getInt("Flight") : LeviathanChained.FLIGHT;
    }
}
