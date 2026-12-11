package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.entity.SoulshotEntity;
import com.cybersicilian.terramity.entity.boss.PortBoss;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The dungeon effigy (specs/trial-spire.md §3.1): the spire's hammer-bearing guard, and what the Guardian summons.
 * Every 80 ticks, with a player within 7 blocks, it slams: soulshots rain around it, and everything on the ground
 * close by is thrown up for 36. No boss bar, and it stays when a player dies.
 */
public class DungeonEffigyEntity extends PortBoss {
    static final MobAnims ANIMS = new MobAnims("idle", "walk", "attack", "death", 0, "slam");
    public static final float SCALE = 1.1F;

    private int timer;

    public DungeonEffigyEntity(EntityType<? extends DungeonEffigyEntity> type, Level level) {
        super(type, level, null, null, ANIMS, 30);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.MAX_HEALTH, 30).add(Attributes.ARMOR, 20)
                .add(Attributes.ATTACK_DAMAGE, 20).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4).add(Attributes.ATTACK_KNOCKBACK, 2);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true) {
            @Override
            public boolean canUse() {
                return !busy() && super.canUse();
            }
        });
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return distanceToSqr(target) <= 4.41;
    }

    @Override
    protected boolean immuneTo(DamageSource source) {
        return super.immuneTo(source) || source.is(DamageTypeTags.IS_FIRE)
                || source.getDirectEntity() instanceof ThrownPotion || source.getDirectEntity() instanceof AreaEffectCloud;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(getTarget() instanceof Player target) || busy()) return;
        getLookControl().setLookAt(target.getX(), getEyeY(), target.getZ());
        if (timer >= 80 && distanceTo(target) < 7) slam();
        else timer++;
    }

    private void slam() {
        play("slam");
        busyFor(26);
        sound(PortSounds.get("stone_slide"), 1F, 0.9F);
        after(8, () -> {
            Vec3 from = position().add(0, 2, 0);
            for (int i = 0; i < 3; i++) SoulshotEntity.fire(this, from, new Vec3(0, 4, 0), 0.66F, 30F, 16);
            level().playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.8F, 0.8F);
            particles(ParticleTypes.POOF, position().add(0, 0.1, 0), 60, 1.66, 0.05);
            for (LivingEntity e : around(position().add(0, -1.5, 0), 2.5, true)) {
                if (!e.onGround()) continue;
                Vec3 v = e.getDeltaMovement();
                e.setDeltaMovement(v.x, 0.6, v.z);
                e.hurtMarked = true;
                e.hurt(damageSources().explosion(null, null), 36F);
            }
            timer = 0;
        });
    }

    @Override
    protected void vanish(Vec3 at) {
        vanishAs(at, PortSounds.get("ascendedbottom"));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Datatimer", timer);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        timer = tag.getInt("Datatimer");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 0.15F, 1F);
    }
}
