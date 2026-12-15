package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The heart of one of the Bailey's four charcoal clamps (docs/bosses/23-kaplan.md § Adds; #1942, not compiled): a
 * glowing knot of the burn at the mound's crown, a linked weak point as a {@link SpanKey} is. It has {@link #SHARE} of
 * Kaplan's health, so it scales with him and his group, takes damage from anything while his fight is on, and cracks
 * in {@link #STAGES} stages. Broken, its clamp collapses into ash and sends no more stokers this fight
 * ({@link KaplanAdds#heartBroken}). The Bailey is forty blocks from the Span: a runner here is not cutting keys, and
 * that is the trade.
 */
public class BaileyClamp extends Entity {
    public static final float SIZE = 1.0F;
    static final float SHARE = 0.03F;
    private static final float ALONE = 20.0F;
    private static final int ORPHAN = 1200;
    public static final int STAGES = 3;

    private static final EntityDataAccessor<Integer> CRACK = SynchedEntityData.defineId(BaileyClamp.class,
            EntityDataSerializers.INT);

    private @Nullable UUID owner;
    private int clamp = -1;
    private float taken;
    private int orphaned;

    public BaileyClamp(EntityType<? extends BaileyClamp> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Sets it as the heart of Bailey clamp {@code clamp} in {@code him}'s fight. */
    void bind(KaplanEntity him, int clamp) {
        this.owner = him.getUUID();
        this.clamp = clamp;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CRACK, 0);
    }

    /** How cracked it is, 0 whole to {@link #STAGES} about to give. */
    public int crack() {
        return entityData.get(CRACK);
    }

    int clamp() {
        return clamp;
    }

    boolean heldBy(KaplanEntity him) {
        return him.getUUID().equals(owner);
    }

    private @Nullable KaplanEntity owner(ServerLevel level) {
        return owner != null && level.getEntity(owner) instanceof KaplanEntity him && him.isAlive() ? him : null;
    }

    float health(@Nullable KaplanEntity him) {
        return him == null ? ALONE : him.getMaxHealth() * SHARE;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount % 10 == 0) {
            level.sendParticles(KaplanEntity.FX.get("ember"), getX(), getY() + SIZE / 2, getZ(), 2, 0.3, 0.3, 0.3, 0.01);
        }
        if (tickCount % 20 != 0) return;
        boolean looked = level.areEntitiesLoaded(ChunkPos.asLong(blockPosition()));
        if (!looked || owner(level) != null) {
            orphaned = 0;
        } else if ((orphaned += 20) >= ORPHAN) {
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || isRemoved() || isInvulnerableTo(source)) return false;
        KaplanEntity him = owner(level);
        Vec3 at = position().add(0, SIZE / 2, 0);
        if (him != null && !him.fighting()) {
            level.sendParticles(KaplanEntity.FX.get("ash"), at.x, at.y, at.z, 4, 0.3, 0.3, 0.3, 0.02);
            return false;
        }
        float health = health(him);
        taken += amount;
        int stage = Math.min(STAGES, (int) (taken / health * (STAGES + 1)));
        boolean wider = stage > crack();
        entityData.set(CRACK, stage);
        level.sendParticles(KaplanEntity.FX.get("cinder"), at.x, at.y, at.z, wider ? 16 : 5, 0.3, 0.3, 0.3, 0.1);
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.slab_crumble", SoundSource.HOSTILE, wider ? 1.6F : 0.8F,
                0.9F + 0.15F * stage);
        if (taken >= health) {
            discard();
            if (him != null) him.actors().adds.heartBroken(level, clamp);
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return super.shouldBeSaved() && owner != null;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        clamp = tag.getInt("Clamp");
        taken = tag.getFloat("Taken");
        entityData.set(CRACK, tag.getInt("Crack"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Clamp", clamp);
        tag.putFloat("Taken", taken);
        tag.putInt("Crack", crack());
    }
}
