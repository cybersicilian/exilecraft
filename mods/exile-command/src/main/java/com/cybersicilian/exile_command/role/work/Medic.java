package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Task;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Tends the hurt: a commandable unit or a player below {@link #HURT} of their health within {@link #RANGE} blocks.
 * Each tending uses one food from the stores near the patient and heals {@link #HEAL}; with no food in the stores,
 * the medic waits (the roster says so).
 */
public final class Medic extends Work {
    public static final int RANGE = 24, STORES = 24;
    public static final float HURT = 0.75F, HEAL = 6F;

    private LivingEntity patient;
    private ItemStack food = ItemStack.EMPTY;
    private boolean lacking;

    public Medic(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        lacking = false;
        Optional<LivingEntity> hurt = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(RANGE),
                        e -> e != mob && e.isAlive() && e.getHealth() < e.getMaxHealth() * HURT
                                && (e instanceof Player p && !p.isSpectator() || e.getType().is(CommandRegistries.COMMANDABLE)))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr));
        if (hurt.isEmpty()) return false;
        food = CoreStores.take(mob.level(), hurt.get().blockPosition(), STORES, s -> s.has(DataComponents.FOOD), 1);
        if (food.isEmpty()) {
            lacking = true;
            return false;
        }
        patient = hurt.get();
        mob.setItemSlot(EquipmentSlot.MAINHAND, food.copy());
        return true;
    }

    @Override
    public boolean tick() {
        if (patient == null || !patient.isAlive()) return false;
        if (!walk(patient.blockPosition(), 2.2)) return true;
        patient.heal(HEAL);
        mob.swing(InteractionHand.MAIN_HAND);
        ((ServerLevel) mob.level()).sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight(),
                patient.getZ(), 3, 0.3, 0.2, 0.3, 0);
        food = ItemStack.EMPTY;
        patient = null;
        return false;
    }

    @Override
    public void stop() {
        super.stop();
        if (!food.isEmpty()) {
            ItemStack rest = CoreStores.put(mob.level(), mob.blockPosition(), STORES, food);
            if (!rest.isEmpty()) mob.spawnAtLocation(rest);
        }
        food = ItemStack.EMPTY;
        patient = null;
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    @Override
    public Task task() {
        return Task.HEALING;
    }

    @Override
    public Task idleTask() {
        return lacking ? Task.WAITING_FOR_MATERIALS : Task.IDLE;
    }
}
