package com.cybersicilian.exile_core.contamination;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Feeding that vanilla's will-it-eat rule does not see (#2817): a horse taking sugar to heal, or mod livestock with
 * their own feeding. When a player offers an animal something it could eat (its breeding food, or any food) outside
 * that rule, the offer is held until the player's next tick: if the stack in that hand has shrunk by then, the animal
 * took it, and it counts as a feeding ({@link GrazeDose#feed}). Players with infinite materials never see the stack
 * shrink, so for them only vanilla's rule counts.
 */
public final class FeedWatch {
    private FeedWatch() {}

    /** One offer awaiting the player's next tick: the fodder as it was, and how many the hand held. */
    record Offer(Animal animal, InteractionHand hand, ItemStack feed, int count) {}

    private static final Map<Player, Offer> OFFERS = new WeakHashMap<>();

    /**
     * {@code player} offers {@code held} in {@code hand} to {@code animal}. Vanilla's rule (its breeding food, to a
     * young one or an adult ready to pair) counts at once; any other food is watched until the next tick.
     */
    static void offer(ServerLevel level, Player player, Animal animal, InteractionHand hand, ItemStack held) {
        if (held.isEmpty()) return;
        boolean breedingFood = animal.isFood(held);
        if (breedingFood && (animal.isBaby() || (animal.getAge() == 0 && animal.canFallInLove()))) {
            GrazeDose.feed(animal, held, LandContamination.now(level));
            return;
        }
        if (player.hasInfiniteMaterials() || !(breedingFood || held.has(DataComponents.FOOD))) return;
        OFFERS.put(player, new Offer(animal, hand, held.copyWithCount(1), held.getCount()));
    }

    /** {@code player}'s tick after an offer: if the hand's stack shrank, the animal ate, and the feeding counts. */
    public static void settle(Player player) {
        Offer o = OFFERS.remove(player);
        if (o == null || !(player.level() instanceof ServerLevel level) || !o.animal.isAlive()) return;
        ItemStack now = player.getItemInHand(o.hand);
        boolean ate = now.isEmpty() || (ItemStack.isSameItemSameComponents(now, o.feed) && now.getCount() < o.count);
        if (ate) GrazeDose.feed(o.animal, o.feed, LandContamination.now(level));
    }
}
