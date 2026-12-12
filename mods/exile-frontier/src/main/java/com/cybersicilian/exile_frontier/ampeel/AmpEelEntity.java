package com.cybersicilian.exile_frontier.ampeel;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The Act 3 electric-draining sea mob ({@code exile_frontier:amp_eel}, {@code Electrophorus aestuans}; #3377,
 * docs/inspiration/2026-12-06-mobs-for-scaling.md § 3 row 5): emits an underwater galvanic pulse every
 * {@link #PULSE_INTERVAL} ticks that drains FE from nearby machines and worn/carried powered gear within
 * {@link #PULSE_RADIUS} blocks. Bronze-cased blocks and bronze gear resist the discharge.
 */
public class AmpEelEntity extends WaterAnimal implements Enemy {
    public static final int PULSE_INTERVAL = 60;
    public static final int PULSE_RADIUS = 8;
    public static final int DRAIN_PER_PULSE = 400;

    public static final TagKey<Block> BRONZE_CASED_BLOCKS =
            TagKey.create(Registries.BLOCK, ExileFrontier.id("bronze_cased"));
    public static final TagKey<Item> BRONZE_CASED_ITEMS =
            TagKey.create(Registries.ITEM, ExileFrontier.id("bronze_cased"));

    public AmpEelEntity(EntityType<? extends AmpEelEntity> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.02F, 0.1F, true);
        this.lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.9)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(2, new RandomSwimmingGoal(this, 1.0, 20));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && isAlive() && !isNoAi() && tickCount % PULSE_INTERVAL == 0
                && level() instanceof ServerLevel serverLevel) {
            pulse(serverLevel);
        }
    }

    /**
     * Emits one galvanic pulse, draining FE from uncased block energy storages and player carried/worn items within
     * {@link #PULSE_RADIUS} blocks while sparing bronze-cased blocks and gear. Returns total FE drained.
     */
    public int pulse(ServerLevel level) {
        int drained = 0;
        BlockPos origin = blockPosition();
        BlockPos min = origin.offset(-PULSE_RADIUS, -PULSE_RADIUS, -PULSE_RADIUS);
        BlockPos max = origin.offset(PULSE_RADIUS, PULSE_RADIUS, PULSE_RADIUS);
        int maxSq = PULSE_RADIUS * PULSE_RADIUS;

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (pos.distSqr(origin) > maxSq || !level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || level.getBlockEntity(pos) == null) continue;
            IEnergyStorage store = energyAtBlock(level, pos);
            if (store == null) continue;
            drained += drainStorage(store, isBronzeCased(level, pos, state));
        }

        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(PULSE_RADIUS))) {
            if (p.isSpectator()) continue;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                drained += drainItemStack(p.getItemBySlot(slot));
            }
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                drained += drainItemStack(inv.getItem(i));
            }
        }

        if (drained > 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(0.5), getZ(),
                    16, 0.8, 0.5, 0.8, 0.12);
            playSound(SoundEvents.GUARDIAN_ATTACK, 0.8F, 1.4F);
        }
        return drained;
    }

    @Nullable
    private static IEnergyStorage energyAtBlock(ServerLevel level, BlockPos pos) {
        IEnergyStorage store = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (store != null) return store;
        for (Direction dir : Direction.values()) {
            store = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, dir);
            if (store != null) return store;
        }
        return null;
    }

    private static int drainItemStack(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        IEnergyStorage store = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (store == null) return 0;
        return drainStorage(store, isBronzeCased(stack));
    }

    /** Drains up to {@link #DRAIN_PER_PULSE} FE from {@code store} unless {@code bronzeCased} is true. */
    public static int drainStorage(@Nullable IEnergyStorage store, boolean bronzeCased) {
        if (bronzeCased || store == null || !store.canExtract() || store.getEnergyStored() <= 0) return 0;
        return store.extractEnergy(DRAIN_PER_PULSE, false);
    }

    /** True when the block or an adjacent casing face is bronze/bellbronze, shielding internal circuits. */
    public static boolean isBronzeCased(Level level, BlockPos pos, BlockState state) {
        if (isBronzeBlock(state)) return true;
        for (Direction dir : Direction.values()) {
            if (isBronzeBlock(level.getBlockState(pos.relative(dir)))) return true;
        }
        return false;
    }

    private static boolean isBronzeBlock(BlockState state) {
        if (state.is(BRONZE_CASED_BLOCKS)) return true;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getPath().toLowerCase(Locale.ROOT).contains("bronze");
    }

    /** True when the item stack is bronze-cased/bronze alloyed and resists electric pulse drain. */
    public static boolean isBronzeCased(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(BRONZE_CASED_ITEMS)) return true;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getPath().toLowerCase(Locale.ROOT).contains("bronze");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.GLOW_SQUID_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GLOW_SQUID_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GLOW_SQUID_DEATH;
    }
}
