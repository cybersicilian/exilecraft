package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** One real serving for the resident. The challenger supplies and eats a second dish. */
final class EatingContest {
    private EatingContest() {}
    private static final String WINNER = "exile_contest_winner", LAST = "exile_contest_served";
    private record Race(UUID challenger, UUID resident, long deadline) {}
    private static final Map<ServerPlayer,Race> races = new WeakHashMap<>();
    private static final Map<Mob,ItemStack> opponents = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(EatingContest::challenge);
        NeoForge.EVENT_BUS.addListener(EatingContest::finish);
        NeoForge.EVENT_BUS.addListener(EatingContest::pace);
    }

    private static boolean dish(ItemStack stack) {
        if (!stack.has(DataComponents.FOOD) || EatingPerks.isLeftover(stack)) return false;
        var food = FoodStacks.food(stack);
        return food != null && food.tier().isDish();
    }

    private static void challenge(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand()!=InteractionHand.MAIN_HAND
                || !p.isShiftKeyDown() || !NicheActs.real(p) || p.isSpectator() || p.isUsingItem()
                || !(e.getTarget() instanceof Mob host) || !(host.getType().is(Pickpocket.TOWNSFOLK) || host instanceof net.minecraft.world.entity.npc.AbstractVillager)
                || host.isBaby() || !host.isAlive() || host.isSleeping() || host.isUsingItem() || host.getTarget()!=null
                || !ExileSkills.has(p,EatingPerks.EATING_CONTEST)) return;
        var data = host.getPersistentData();
        ItemStack meal = p.getMainHandItem();
        if (meal.isEmpty()) {
            if (!data.hasUUID(WINNER) || !Characters.is(p,data.getUUID(WINNER))) return;
            serve(p,host);
        } else {
            if (!dish(meal) || !host.getOffhandItem().isEmpty()) return;
            host.setItemInHand(InteractionHand.OFF_HAND,meal.copyWithCount(1));
            hostsStarting.add(host);
            try { host.startUsingItem(InteractionHand.OFF_HAND); }
            finally { hostsStarting.remove(host); }
            if (!host.isUsingItem()) {
                host.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                return;
            }
            opponents.put(host,host.getOffhandItem().copy());
            meal.consume(1,p);
            races.put(p,new Race(Characters.id(p),host.getUUID(),p.level().getGameTime()+host.getUseItemRemainingTicks()));
            Cue.burst(p.serverLevel(),host.getEyePosition(),SoundEvents.NOTE_BLOCK_BELL.value(),.8f,1,ParticleTypes.HAPPY_VILLAGER,3);
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    private static final java.util.Set<Mob> hostsStarting = new java.util.HashSet<>();

    private static void pace(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof Mob mob && !mob.level().isClientSide() && hostsStarting.contains(mob))
            e.setDuration(e.getDuration()+30+mob.getRandom().nextInt(31));
    }

    private static void finish(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            ItemStack entered = opponents.remove(mob);
            if (entered != null && ItemStack.matches(entered,e.getItem())) {
                if (!e.getResultStack().isEmpty()) mob.spawnAtLocation(e.getResultStack());
                else e.getItem().get(DataComponents.FOOD).usingConvertsTo().ifPresent(stack -> mob.spawnAtLocation(stack.copy()));
                e.setResultStack(ItemStack.EMPTY);
            }
            return;
        }
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Race race = races.remove(p);
        if (race==null || !Characters.is(p,race.challenger) || !dish(e.getItem()) || p.level().getGameTime()>=race.deadline
                || !(p.serverLevel().getEntity(race.resident) instanceof Mob host) || !host.isAlive()
                || host.distanceToSqr(p)>36 || !host.isUsingItem() || host.getUsedItemHand()!=InteractionHand.OFF_HAND
                || !dish(host.getUseItem()) || !opponents.containsKey(host) || !ItemStack.matches(opponents.get(host),host.getUseItem())
                || !ExileSkills.has(p,EatingPerks.EATING_CONTEST)) return;
        host.getPersistentData().putUUID(WINNER,race.challenger);
        serve(p,host);
    }

    private static void serve(ServerPlayer p, Mob host) {
        var d = host.getPersistentData();
        long today = FoodStacks.today(p.level());
        if (d.contains(LAST) && d.getLong(LAST)>=today) return;
        d.putLong(LAST,today);
        ItemStack meal = new ItemStack(host.getRandom().nextBoolean()?Items.RABBIT_STEW:Items.MUSHROOM_STEW);
        FoodStacks.stampCooked(meal,p.level(),2,50);
        p.getInventory().placeItemBackInInventory(meal);
        Cue.burst(p.serverLevel(),host.getEyePosition(),SoundEvents.VILLAGER_CELEBRATE,.8f,1.1f,ParticleTypes.HAPPY_VILLAGER,6);
    }
}
