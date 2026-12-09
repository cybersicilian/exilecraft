package com.cybersicilian.exile_frontier.boss.parts;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * An ordinary monster with Monster Expansion's monster parts, as a {@link PartedBoss} has them (Ian, 2026-12-03: "it
 * should also have monster parts", of the Splinter Matriarch's brood): hitboxes on its GeckoLib model's bones, zones
 * with their own hitzones that crack and break by their own hits, Monster Expansion's damage numbers, and its damage
 * drawn on it, cracks or wounds as its material has it ({@link Cracks}; the renderer's {@code BossCracks} and
 * {@code BossWear}). A brood spider, a hound, a golem: anything with a body worth aiming at, with no boss bar, arena
 * or music. It names its model and parts in {@link #partSpec}, answers a break in {@link #onPartBroken}, and draws
 * through a {@code BossGeoRenderer} with a {@code <model>_cracks.png} beside its skin ({@code bosses.py CRACKS}).
 */
public abstract class PartedMob extends Monster implements Parted {
    /** Each zone's crack level, four bits a zone, as {@link PartedBoss#PART_CRACKS} has a boss's. */
    public static final List<EntityDataAccessor<Long>> PART_CRACKS = List.of(
            SynchedEntityData.defineId(PartedMob.class, EntityDataSerializers.LONG),
            SynchedEntityData.defineId(PartedMob.class, EntityDataSerializers.LONG));

    private @Nullable BossParts parts;
    private @Nullable Cracks cracks;

    protected PartedMob(EntityType<? extends PartedMob> type, Level level) {
        super(type, level);
    }

    /** The mob's model, hitboxes and zones. Called once, after construction. */
    protected abstract BossParts.Spec partSpec();

    /** A zone just broke at {@code at}: by a blow ({@code source}), or shattered outright (null). Server only. */
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {}

    @Override
    public BossParts parts() {
        if (parts == null) {
            parts = new BossParts(this, new PartHooks<>(this, PART_CRACKS, bone -> null, this::onPartBroken),
                    partSpec());
        }
        return parts;
    }

    @Override
    public Cracks cracks() {
        if (cracks == null) cracks = new Cracks(this, parts());
        return cracks;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (EntityDataAccessor<Long> crack : PART_CRACKS) builder.define(crack, 0L);
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        return part instanceof BossPartEntity<?> hitbox && parts().hurt(hitbox, source, amount);
    }

    /** Every blow, past the subclass's own rules: on the part its line meets, with its damage number. */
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
