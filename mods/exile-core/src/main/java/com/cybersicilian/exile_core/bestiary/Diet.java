package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.DietScan;
import com.cybersicilian.exile_core.mixin.nature.TemptGoalAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * What creatures like to eat, and how a player finds out: a food is learned when it is offered to the creature or the
 * creature comes to it in the player's hand, and each new one is a study. A full page knows them all.
 */
public final class Diet {
    private Diet() {}

    /** One stack of every item but air, made once and shared by every creature a reading tests (the tests only read it). */
    static List<ItemStack> everyItem() {
        return BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).map(ItemStack::new).toList();
    }

    /** Every item a creature breeds on or comes to, out of {@code items} ({@link #everyItem}), read at once. */
    static List<String> of(LivingEntity body, List<ItemStack> items) {
        return names(scan(body, items, null).finish());
    }

    /**
     * The reading of every item a creature breeds on or comes to, to be run a piece at a time ({@link DietScan}).
     * {@code mayEat} says which items {@link Animal#isFood} is worth asking about, for an animal whose mod makes the
     * asking dear ({@code LegacyFoods}); null asks about all. What it comes to is asked of every item either way.
     */
    static DietScan<ItemStack> scan(LivingEntity body, List<ItemStack> items, @Nullable Predicate<ItemStack> mayEat) {
        List<Predicate<ItemStack>> comesTo = new ArrayList<>();
        BodyTrait.goals(body).filter(TemptGoal.class::isInstance).forEach(g -> comesTo.add(((TemptGoalAccess) g).exile$items()));
        Predicate<ItemStack> eats = body instanceof Animal a ? a::isFood : null;
        return new DietScan<>(items, eats, mayEat, comesTo);
    }

    /** The ids of the liked items a finished scan found. */
    static List<String> names(List<ItemStack> liked) {
        return liked.stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()).toList();
    }

    /** The foods a player's page names: all of them once it is full, else those it has been seen to like. */
    static List<String> known(BestiaryEntry entry, BestiaryStudies studies, boolean full) {
        List<String> all = BestiaryNature.foods(entry.entity());
        ResourceLocation id = ResourceLocation.parse(entry.entity());
        return full ? all : all.stream().filter(f -> studies.knowsFood(id, f)).toList();
    }

    static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof LivingEntity who) offer(p, who, e.getItemStack());
    }

    /** Learns the food if the creature likes it and the player didn't know. */
    public static void offer(ServerPlayer p, LivingEntity who, ItemStack food) {
        if (food.isEmpty() || p instanceof FakePlayer) return;
        BestiaryEntry entry = BestiaryBook.of(BuiltInRegistries.ENTITY_TYPE.getKey(who.getType())).orElse(null);
        if (entry == null) return;
        String item = BuiltInRegistries.ITEM.getKey(food.getItem()).toString();
        if (!BestiaryNature.foods(entry.entity()).contains(item)) return;
        ResourceLocation id = ResourceLocation.parse(entry.entity());
        if (!Bestiary.studies(p).learnFood(id, item)) return;
        Bestiary.study(p, id, 1);
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.5f, 1.1f);
    }
}
