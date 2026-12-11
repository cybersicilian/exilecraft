package com.cybersicilian.terramity.entity;

import com.cybersicilian.terramity.block.PortBlocks;
import com.cybersicilian.terramity.item.PortItems;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Terramity's gnomes (specs/gnomes.md §1-2), one class for both kinds.
 * <ul>
 *   <li><b>Cave gnome</b> ({@code terramity:cave_gnome}, "Gnome"): neutral, follows a held diamond, and trades its red
 *   hat for one (then goes bald and trades no more). The hat is Gob's summon key. Killed by day under open sky, it
 *   turns to stone and leaves a gnome statue.</li>
 *   <li><b>Royal gnome</b>: hostile, fast and hard-hitting; only Gob summons them (and the spawn egg).</li>
 * </ul>
 * Changes from upstream: no vanilla XP; the boss-drop barter is cut with the boss drops (FORK.md); trading runs on the
 * server only; melee reach is vanilla's, not MCreator's shortened one; cave gnomes spawn on the ground, not in mid-air.
 */
public class GnomeEntity extends Monster implements GeoEntity {
    public enum Kind { cave, royal }

    private static final EntityDataAccessor<Boolean> BALD = SynchedEntityData.defineId(GnomeEntity.class, EntityDataSerializers.BOOLEAN);
    static final MobAnims ANIMS = new MobAnims("idle", "walk", "attack", null, 4);

    private final Kind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public GnomeEntity(EntityType<? extends GnomeEntity> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = 0;
    }

    public Kind kind() {
        return kind;
    }

    public boolean bald() {
        return entityData.get(BALD);
    }

    /** The texture stem: a cave gnome's goes bald once its hat is traded. */
    public String texture() {
        return kind == Kind.royal ? "forest_gnome" : bald() ? "gnome_bald" : "gnome";
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        boolean royal = kind == Kind.royal;
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, royal ? 0.375 : 0.35)
                .add(Attributes.MAX_HEALTH, royal ? 14 : 10)
                .add(Attributes.ATTACK_DAMAGE, royal ? 10 : 3)
                .add(Attributes.FOLLOW_RANGE, royal ? 32 : 16)
                .add(Attributes.KNOCKBACK_RESISTANCE, royal ? 0.1 : 0);
    }

    /** Cave gnomes: overworld, not water, on solid ground (upstream let them appear anywhere, mid-air included). */
    public static boolean canSpawn(EntityType<? extends GnomeEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        var biome = level.getBiome(pos);
        return biome.is(BiomeTags.IS_OVERWORLD) && !biome.is(Tags.Biomes.IS_AQUATIC)
                && level.getBlockState(pos.below()).isValidSpawn(level, pos.below(), type);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BALD, false);
    }

    @Override
    protected void registerGoals() {
        if (kind == Kind.royal) {
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.33, false));
            goalSelector.addGoal(3, new RandomLookAroundGoal(this));
            goalSelector.addGoal(4, new FloatGoal(this));
            goalSelector.addGoal(5, new RandomStrollGoal(this, 0.7));
            return;
        }
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(3, new TemptGoal(this, 1.0, Ingredient.of(Items.DIAMOND), false));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        goalSelector.addGoal(5, new FloatGoal(this));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10F));
    }

    /** A diamond buys a cave gnome's red hat, once. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (kind != Kind.cave || bald() || !held.is(Items.DIAMOND)) return super.mobInteract(player, hand);
        if (level() instanceof ServerLevel server) {
            held.consume(1, player);
            ItemStack hat = new ItemStack(PortItems.RED_GNOME_HAT.get());
            if (!player.getInventory().add(hat)) player.drop(hat, false);
            entityData.set(BALD, true);
            setPersistenceRequired();
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.WANDERING_TRADER_YES, SoundSource.NEUTRAL, 1F, 1.2F);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.2, getZ(), 8, 0.2, 0.2, 0.2, 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                                  @Nullable SpawnGroupData data) {
        if (kind == Kind.royal && level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SPIT, getX(), getY(), getZ(), 20, 0, 0, 0, 0.2);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** A cave gnome killed by day under open sky turns to stone: it leaves a gnome statue. */
    @Override
    protected void tickDeath() {
        if (++deathTime < 20 || level().isClientSide || isRemoved()) return;
        BlockPos pos = blockPosition();
        if (kind == Kind.cave && level() instanceof ServerLevel server && server.canSeeSkyFromBelowWater(pos) && server.isDay()) {
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 20, 1, 1, 1, 0.05);
            ItemEntity statue = new ItemEntity(server, getX(), getY(), getZ(), new ItemStack(PortBlocks.get("gnome_statue").get()));
            statue.setPickUpDelay(10);
            server.addFreshEntity(statue);
            server.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.NEUTRAL, 1F, 1F);
        }
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Bald", bald());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(BALD, tag.getBoolean("Bald"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ILLUSIONER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WOLF_STEP, 0.15F, 1F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ANIMS.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
