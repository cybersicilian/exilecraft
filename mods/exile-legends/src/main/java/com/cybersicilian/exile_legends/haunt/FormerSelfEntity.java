package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile_commons.look.Wearer;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Former Self ({@code exile_legends:former_self}, #3242): a player's past Iteration walking a Haunt's rooms in a copy
 * of the gear that player last died in. Uses the existing humanoid {@link Wearer} rig.
 *
 * <p><b>No-dupe rule:</b> a Former Self NEVER drops its copied equipment or any loot of its own — drop chances are
 * locked to zero on every slot, {@link #dropEquipment()} and {@link #dropCustomDeathLoot} are no-ops, {@link #shouldDropLoot()}
 * returns false, and {@link Haunts} also clears any {@code LivingDropsEvent} drops for this entity.
 */
public class FormerSelfEntity extends PathfinderMob implements Wearer {
    public static final EquipmentSlot[] LOADOUT_SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    @Nullable private UUID ownerUuid;
    private int iteration = 1;

    public FormerSelfEntity(EntityType<? extends FormerSelfEntity> type, Level level) {
        super(type, level);
        lockNoDupe();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 32.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
    }

    /** Configures identity and dresses this Former Self in non-droppable copies of {@code loadout}. */
    public void mirrorPlayer(@Nullable UUID owner, String playerName, int iterationNumber, List<ItemStack> loadout) {
        this.ownerUuid = owner;
        this.iteration = Math.max(1, iterationNumber);
        String who = (playerName == null || playerName.isBlank()) ? "Exile" : playerName;
        setCustomName(Component.translatable("entity.exile_legends.former_self.named", who, this.iteration));
        setCustomNameVisible(true);
        for (int i = 0; i < LOADOUT_SLOTS.length; i++) {
            ItemStack copy = (loadout != null && i < loadout.size() && !loadout.get(i).isEmpty())
                    ? loadout.get(i).copyWithCount(1)
                    : ItemStack.EMPTY;
            setItemSlot(LOADOUT_SLOTS[i], copy);
        }
        lockNoDupe();
        setPersistenceRequired();
    }

    public void lockNoDupe() {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
        setCanPickUpLoot(false);
    }

    public int iteration() {
        return iteration;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        super.setItemSlot(slot, stack);
        setDropChance(slot, 0.0F);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected void dropEquipment() {
        // Intentional no-op: copied player gear must never duplicate.
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        // Intentional no-op: Former Selves drop nothing of themselves.
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public UUID lookSeed() {
        return ownerUuid != null ? ownerUuid : getUUID();
    }

    @Override
    public String outfit() {
        return "former_self";
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUuid != null) tag.putUUID("Owner", ownerUuid);
        tag.putInt("Iteration", iteration);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ownerUuid = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        iteration = Math.max(1, tag.getInt("Iteration"));
        lockNoDupe();
    }
}
