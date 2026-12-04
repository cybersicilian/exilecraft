package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A {@link FrontierBoss} whose body is split into Monster Expansion's part hitboxes ({@link BossParts}): it names its
 * model, hitboxes and zones in {@link #partSpec}, and answers a broken zone in {@link #onPartBroken}. Every hit that
 * lands, on a part or on its own box, shows Monster Expansion's damage number to the player who struck it, larger
 * and brighter on a weak spot, the way its large monsters show theirs ({@link PartBlows}). An ordinary monster gets
 * the same through {@link PartedMob}.
 */
public abstract class PartedBoss extends FrontierBoss implements Parted {
    /**
     * Each zone's crack level ({@link BossParts#level}), four bits a zone in the order the spec lists them, sixteen
     * zones a long: {@link BossParts#MAX_ZONES} in all.
     */
    public static final List<EntityDataAccessor<Long>> PART_CRACKS = List.of(
            SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG),
            SynchedEntityData.defineId(PartedBoss.class, EntityDataSerializers.LONG));

    private @Nullable BossParts parts;
    private @Nullable Cracks cracks;

    protected PartedBoss(EntityType<? extends PartedBoss> type, Level level, BossEvent.BossBarColor color,
            BossEvent.BossBarOverlay overlay, double sealRadius) {
        super(type, level, color, overlay, sealRadius);
    }

    /** The boss's model, hitboxes and zones. Called once, after construction. */
    protected abstract BossParts.Spec partSpec();

    /** A zone just broke at {@code at}: by a blow ({@code source}), or shattered outright (null). Server only. */
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {}

    /**
     * Where the part on {@code bone} is while it is away from the body (a bell out on the wing), or null while it is on
     * it. Server only. Meanwhile its hitbox comes off the body, and its cracks and break land where it is
     * ({@link BossParts#hurtAway}).
     */
    protected @Nullable Vec3 partAway(String bone) {
        return null;
    }

    @Override
    public BossParts parts() {
        if (parts == null) {
            parts = new BossParts(this, new PartHooks<>(this, PART_CRACKS, this::partAway, this::onPartBroken), partSpec());
        }
        return parts;
    }

    /** How far its damage cracks have spread, for the renderer (client side; see {@link Cracks}). */
    @Override
    public Cracks cracks() {
        if (cracks == null) cracks = new Cracks(this, parts());
        return cracks;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (EntityDataAccessor<Long> cracks : PART_CRACKS) builder.define(cracks, 0L);
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        return part instanceof BossPartEntity<?> hitbox && parts().hurt(hitbox, source, amount);
    }

    /**
     * Every blow, once the boss's own rules (its subclass's {@code hurt}) have had it: it lands on the part its line
     * meets, and the striker sees its damage number ({@link BossParts#struck}).
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return parts().struck(source, amount, super::hurt);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) parts().tick();
        else cracks().tick();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        parts().save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        parts().load(tag);
    }
}
