package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class PetLessons {
    private PetLessons() {}
    private static final String PATS = "exile_lessons", LAST = "exile_last_pat";
    private static final Map<TamableAnimal, Fetch> TASKS = new WeakHashMap<>();
    private record Fetch(UUID owner, UUID item, long until) {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (e.getEntity() instanceof ItemEntity item && e.getLevel() instanceof net.minecraft.server.level.ServerLevel
                    && item.getPersistentData().getBoolean("exile_fetched")) {
                item.stopRiding();
                item.getPersistentData().remove("exile_fetched");
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!TASKS.isEmpty() && e.getServer().getTickCount() % 5 == 0)
                TASKS.entrySet().removeIf(t -> step(t.getKey(),t.getValue()));
        });
    }

    static int learned(int pats) { return Math.min(3, Math.max(0, pats / 3)); }

    static int practice(ServerPlayer p, TamableAnimal pet, String key) {
        var data = pet.getPersistentData();
        long now = p.level().getGameTime();
        if (data.contains(LAST) && now - data.getLong(LAST) < 20) return -1;
        data.putLong(LAST, now);
        int pats = Math.min(10, data.getInt(PATS) + 1);
        data.putInt(PATS,pats);
        int skills = learned(pats);
        if (skills == 0) {
            p.displayClientMessage(Component.translatable("exile_core.pet.learning",pats),true);
            return -1;
        }
        int action = pats == skills * 3 ? skills - 1 : (data.getInt(key)+1) % skills;
        data.putInt(key, action);
        var old = TASKS.remove(pet);
        if (old != null) release(pet,old);
        pet.setOrderedToSit(action == 0);
        if (action == 0) pet.getNavigation().stop();
        if (action == 1) pet.getNavigation().moveTo(p,1.3);
        if (action == 2) p.serverLevel().getEntitiesOfClass(ItemEntity.class,pet.getBoundingBox().inflate(12),
                item -> eligible(item,p) && !item.hasPickUpDelay() && pet.hasLineOfSight(item))
                .stream().min(Comparator.comparingDouble(item -> item.distanceToSqr(pet)))
                .ifPresent(item -> TASKS.put(pet,new Fetch(p.getUUID(),item.getUUID(),now+400)));
        p.displayClientMessage(Component.translatable(switch (action) {
            case 0 -> "exile_core.pet.sit";
            case 1 -> "exile_core.pet.heel";
            default -> "exile_core.pet.fetch";
        }),true);
        return action;
    }

    private static boolean eligible(ItemEntity drop, ServerPlayer p) {
        return drop.isAlive() && !drop.isPassenger() && (drop.getTarget()==null || drop.getTarget().equals(p.getUUID())) && (drop.getOwner()==null || drop.getOwner()==p);
    }

    private static void release(TamableAnimal pet, Fetch f) {
        for (var rider : pet.getPassengers()) if (rider.getUUID().equals(f.item)) {
            rider.stopRiding();
            rider.getPersistentData().remove("exile_fetched");
        }
    }

    private static boolean step(TamableAnimal pet, Fetch f) {
        var level = (net.minecraft.server.level.ServerLevel)pet.level();
        if (!pet.isAlive() || pet.isOrderedToSit() || level.getGameTime() >= f.until
                || !(level.getPlayerByUUID(f.owner) instanceof ServerPlayer p) || !pet.isOwnedBy(p)
                || !(level.getEntity(f.item) instanceof ItemEntity drop)) {
            release(pet,f);
            return true;
        }
        if (drop.getVehicle() == pet) {
            if (pet.distanceToSqr(p) > 3) pet.getNavigation().moveTo(p,1.35);
            else {
                release(pet,f);
                drop.setNoPickUpDelay();
                drop.playerTouch(p);
                return true;
            }
        } else if (!eligible(drop,p)) return true;
        else if (pet.distanceToSqr(drop) > 2) pet.getNavigation().moveTo(drop,1.3);
        else if (!drop.startRiding(pet,true)) return true;
        else drop.getPersistentData().putBoolean("exile_fetched",true);
        return false;
    }

    static void speak(ServerPlayer p, Animal animal) {
        Component thought;
        if (animal.getLastHurtByMob() != null)
            thought = Component.translatable("exile_core.pet.fear",animal.getLastHurtByMob().getDisplayName());
        else if (animal.getHealth() < animal.getMaxHealth()/2)
            thought = Component.translatable("exile_core.pet.hurt");
        else if (animal.isInLove()) thought = Component.translatable("exile_core.pet.love");
        else {
            thought = Component.translatable("exile_core.pet.hungry");
            for (var food : List.of(Items.WHEAT, Items.CARROT, Items.WHEAT_SEEDS, Items.COD, Items.BEEF, Items.BAMBOO,
                    Items.DANDELION, Items.SWEET_BERRIES, Items.SEAGRASS, Items.SLIME_BALL, Items.HAY_BLOCK, Items.GOLDEN_CARROT)) {
                if (!animal.isFood(food.getDefaultInstance())) continue;
                thought = Component.translatable("exile_core.pet.food",food.getDescription());
                break;
            }
        }
        p.displayClientMessage(Component.translatable("exile_core.pet.says",animal.getDisplayName(),thought),true);
    }
}
