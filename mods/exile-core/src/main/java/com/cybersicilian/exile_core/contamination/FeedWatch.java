package com.cybersicilian.exile_core.contamination;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Feeding that vanilla's will-it-eat rule does not see (#2817): a horse taking sugar to heal, or mod livestock with
 * their own feeding (any {@link GrazeDose#bodied} mob, not only an {@link Animal}, #2822). When a player offers
 * livestock something it could eat (its breeding food, or any food) outside that rule, the offer is held until the
 * player's next tick: if the stack in that hand has shrunk by then, the animal took it, and it counts as a feeding
 * ({@link GrazeDose#feed}). Each hand's offer is held on its own, so food in both hands never drops the main hand's
 * (#2822). Players with infinite materials never see the stack shrink, so for them only vanilla's rule counts.
 */
public final class FeedWatch {
    private FeedWatch() {}

    /** One offer awaiting the player's next tick: the fodder as it was, and how many the hand held. */
    record Offer(Mob animal, ItemStack feed, int count) {}

    private static final Map<Player, EnumMap<InteractionHand, Offer>> OFFERS = new WeakHashMap<>();

    /**
     * {@code player} offers {@code held} in {@code hand} to {@code animal}. Vanilla's rule (an {@link Animal}'s breeding
     * food, to a young one or an adult ready to pair) counts at once; any other food is watched until the next tick.
     */
    static void offer(ServerLevel level, Player player, Mob animal, InteractionHand hand, ItemStack held) {
        if (held.isEmpty()) return;
        boolean breedingFood = false;
        if (animal instanceof Animal a && a.isFood(held)) {
            if (a.isBaby() || (a.getAge() == 0 && a.canFallInLove())) {
                GrazeDose.feed(animal, held, LandContamination.now(level));
                return;
            }
            breedingFood = true;
        }
        if (player.hasInfiniteMaterials() || !(breedingFood || held.has(DataComponents.FOOD))) return;
        OFFERS.computeIfAbsent(player, p -> new EnumMap<>(InteractionHand.class))
                .put(hand, new Offer(animal, held.copyWithCount(1), held.getCount()));
    }

    /** {@code player}'s tick after an offer: each hand whose stack shrank fed its animal, and the feeding counts. */
    public static void settle(Player player) {
        EnumMap<InteractionHand, Offer> held = OFFERS.remove(player);
        if (held == null || !(player.level() instanceof ServerLevel level)) return;
        held.forEach((hand, o) -> {
            if (!o.animal.isAlive()) return;
            ItemStack now = player.getItemInHand(hand);
            boolean ate = now.isEmpty() || (ItemStack.isSameItemSameComponents(now, o.feed) && now.getCount() < o.count);
            if (ate) GrazeDose.feed(o.animal, o.feed, LandContamination.now(level));
        });
    }
}
