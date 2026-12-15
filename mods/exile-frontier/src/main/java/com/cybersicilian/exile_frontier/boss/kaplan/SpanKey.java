package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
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

import java.util.UUID;

/**
 * A key of Kaplan's Span (docs/bosses/23-kaplan.md, Summon and arena): an iron pin through an outer bearer's end at a
 * bay's corner, at deck level. Four hold each bay. A key takes {@link #SHARE} of his max health to pull, from anything:
 * blades, fire, explosions, contraptions and his own blows (his Felling Stroke cuts the keys in its lane, {@link
 * #strike}). It cracks in {@link #STAGES} stages on the way, and pulled, it tells his {@link SpanBays}, whose bay
 * creaks and falls once its last key is out. While he kneels the keys hold: the fight starts when a player steps onto
 * the Span.
 */
public class SpanKey extends Entity {
    private static final BossParticles.Set FX = BossParticles.of("kaplan");
    /** Its box: a wedge 0.8 wide and 1.2 tall, standing on the deck. */
    public static final float SIZE = 0.8F;
    public static final float HEIGHT = 1.2F;
    /** A key's health as a share of his, so keys scale with him and his group (the plan's 6%). */
    static final float SHARE = 0.06F;
    /** Its health when he can't be found to measure by. */
    private static final float ALONE = 40.0F;
    /** Ticks it waits with his ground loaded and him nowhere near before it lets go: a key left from a kill unloaded. */
    private static final int ORPHAN = 1200;
    public static final int STAGES = 3;

    private static final EntityDataAccessor<Integer> CRACK = SynchedEntityData.defineId(SpanKey.class,
            EntityDataSerializers.INT);

    private @Nullable UUID owner;
    private int bay = -1;
    private int corner = -1;
    private float taken;
    private int orphaned;
    /** How many times a plain key's health it has: the King's Bay's in the Last Fall have double. */
    private float tough = 1.0F;

    public SpanKey(EntityType<? extends SpanKey> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Pins it as key {@code corner} of bay {@code bay} under {@code him}. */
    void pin(KaplanEntity him, int bay, int corner) {
        this.owner = him.getUUID();
        this.bay = bay;
        this.corner = corner;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CRACK, 0);
    }

    /** How cracked it is, 0 whole to {@link #STAGES} about to give. */
    public int crack() {
        return entityData.get(CRACK);
    }

    int bay() {
        return bay;
    }

    int corner() {
        return corner;
    }

    boolean heldBy(KaplanEntity him) {
        return him.getUUID().equals(owner);
    }

    private @Nullable KaplanEntity owner(ServerLevel level) {
        return owner != null && level.getEntity(owner) instanceof KaplanEntity him && him.isAlive() ? him : null;
    }

    /** Its whole health: a share of his, times its toughness. */
    float health(@Nullable KaplanEntity him) {
        return (him == null ? ALONE : him.getMaxHealth() * SHARE) * tough;
    }

    /** Makes it {@code times} as hard to pull as a plain key (the King's Bay's keys in the Last Fall). */
    void toughen(float times) {
        tough = Math.max(1.0F, times);
    }

    float tough() {
        return tough;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && tickCount % 20 == 0) {
            boolean looked = level.areEntitiesLoaded(ChunkPos.asLong(blockPosition()));
            if (!looked || owner(level) != null) {
                orphaned = 0;
            } else if ((orphaned += 20) >= ORPHAN) {
                discard();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || isRemoved() || isInvulnerableTo(source)) return false;
        KaplanEntity him = owner(level);
        if (him != null && !him.fighting()) {
            spark(level, false);
            return false;
        }
        take(level, him, amount);
        return true;
    }

    /** One of his own blows lands on it: it takes {@code share} of its whole health. */
    void strike(float share) {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            KaplanEntity him = owner(level);
            take(level, him, health(him) * share);
        }
    }

    private void take(ServerLevel level, @Nullable KaplanEntity him, float amount) {
        float health = health(him);
        taken += amount;
        int stage = Math.min(STAGES, (int) (taken / health * (STAGES + 1)));
        boolean wider = stage > crack();
        entityData.set(CRACK, stage);
        spark(level, wider);
        if (taken >= health) {
            Vec3 at = position().add(0, HEIGHT / 2, 0);
            level.sendParticles(FX.get("iron_chip"), at.x, at.y, at.z, 24, 0.25, 0.3, 0.25, 0.2);
            BossSound.play(level, at, "entity.kaplan.key_pull", 2.0F, 0.6F);
            discard();
            if (him != null) him.bays().keyPulled(level, bay, corner);
        }
    }

    private void spark(ServerLevel level, boolean wider) {
        Vec3 at = position().add(0, HEIGHT / 2, 0);
        level.sendParticles(FX.get("iron_chip"), at.x, at.y, at.z, wider ? 14 : 4, 0.2, 0.25, 0.2, 0.12);
        BossSound.play(level, at.x, at.y, at.z, "entity.kaplan.key_crack", SoundSource.HOSTILE, wider ? 1.6F : 0.9F,
                0.7F + 0.12F * crack());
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
        bay = tag.getInt("Bay");
        corner = tag.getInt("Corner");
        taken = tag.getFloat("Taken");
        tough = tag.contains("Tough") ? tag.getFloat("Tough") : 1.0F;
        entityData.set(CRACK, tag.getInt("Crack"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Bay", bay);
        tag.putInt("Corner", corner);
        tag.putFloat("Taken", taken);
        if (tough != 1.0F) tag.putFloat("Tough", tough);
        tag.putInt("Crack", crack());
    }
}
