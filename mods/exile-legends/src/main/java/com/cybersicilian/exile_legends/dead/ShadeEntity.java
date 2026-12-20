package com.cybersicilian.exile_legends.dead;

import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The shade of a townsperson left unburied, as they looked but pale: harmless, wandering the town at night. It never attacks, can't
 * be hurt, shies from light, and is gone at dawn or as soon as its body is buried.
 */
public class ShadeEntity extends PathfinderMob implements Wearer {
    private static final EntityDataAccessor<Optional<UUID>> DEPARTED =
            SynchedEntityData.defineId(ShadeEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> SPECIALIST =
            SynchedEntityData.defineId(ShadeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TRADE =
            SynchedEntityData.defineId(ShadeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SPECIES =
            SynchedEntityData.defineId(ShadeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SLENDER =
            SynchedEntityData.defineId(ShadeEntity.class, EntityDataSerializers.BOOLEAN);

    private boolean dressed;

    public ShadeEntity(EntityType<? extends ShadeEntity> type, Level level) {
        super(type, level);
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DEPARTED, Optional.empty());
        builder.define(SPECIALIST, "");
        builder.define(TRADE, "");
        builder.define(SPECIES, "");
        builder.define(SLENDER, false);
    }

    public void setDeparted(Departed d) {
        looksLike(d);
        setCustomName(Component.translatable("entity.exile_legends.shade.of", d.name));
        setCustomNameVisible(false);
    }

    /** They look as they did: their own id's face, their trade's clothes, a specialist's own look. */
    private void looksLike(Departed d) {
        dressed = true;
        entityData.set(DEPARTED, Optional.of(d.id));
        entityData.set(SPECIALIST, d.specialist);
        entityData.set(TRADE, d.trade);
        entityData.set(SPECIES, d.species);
        entityData.set(SLENDER, Optional.ofNullable(ResourceLocation.tryParse(d.specialist)).map(ResidentDefinitions::get)
                .flatMap(ResidentDefinition::slim).orElseGet(() -> Looks.female(d.id)));
    }

    @Nullable
    public UUID departed() {
        return entityData.get(DEPARTED).orElse(null);
    }

    @Override
    public UUID lookSeed() {
        return entityData.get(DEPARTED).orElse(getUUID());
    }

    @Override
    public String outfit() {
        return entityData.get(TRADE);
    }

    /** The species they were (#2102); the look kit's default for a record that has none. */
    @Override
    public String species() {
        String s = entityData.get(SPECIES);
        return s.isEmpty() ? Wearer.super.species() : s;
    }

    @Override
    public String person() {
        return entityData.get(SPECIALIST);
    }

    @Override
    public boolean slender() {
        return entityData.get(SLENDER);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FleeLightGoal(this));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server && tickCount % 20 == 0) {
            Departed d = departed() == null ? null : DeadData.get(server.getServer()).dead.get(departed());
            if (d == null || d.buried() || !uuidMatches(d) || Towns.town(server.getServer(), d.town)
                    .map(town -> !TownClock.night(server, town)).orElseGet(server::isDay)) discard();
            else if (!dressed) looksLike(d); // loaded from disk: only who it is of is saved
        }
    }

    private boolean uuidMatches(Departed d) {
        return getUUID().equals(d.shade);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (departed() != null) tag.putUUID("Departed", departed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DEPARTED, tag.hasUUID("Departed") ? Optional.of(tag.getUUID("Departed")) : Optional.empty());
    }

    /** Walks off toward the darkest nearby spot when standing in light. */
    static final class FleeLightGoal extends Goal {
        private static final int BRIGHT = 9;
        private final ShadeEntity shade;
        @Nullable
        private Vec3 target;

        FleeLightGoal(ShadeEntity shade) {
            this.shade = shade;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private int light(BlockPos pos) {
            return shade.level().getMaxLocalRawBrightness(pos);
        }

        @Override
        public boolean canUse() {
            if (light(shade.blockPosition()) <= BRIGHT) return false;
            Vec3 best = null;
            int bestLight = light(shade.blockPosition());
            for (int i = 0; i < 8; i++) {
                Vec3 p = DefaultRandomPos.getPos(shade, 10, 4);
                if (p == null) continue;
                int l = light(BlockPos.containing(p));
                if (l < bestLight) {
                    best = p;
                    bestLight = l;
                }
            }
            target = best;
            return best != null;
        }

        @Override
        public void start() {
            if (target != null) shade.getNavigation().moveTo(target.x, target.y, target.z, 0.9);
        }

        @Override
        public boolean canContinueToUse() {
            return !shade.getNavigation().isDone();
        }
    }
}
