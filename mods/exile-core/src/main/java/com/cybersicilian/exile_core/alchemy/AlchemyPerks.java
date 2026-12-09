package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Alchemy perks that act on drinking (#2421). The cauldron's perks (Curdle Ward, Dead Centre) ride the brewer, read in
 * {@link AlchemyPlayers#brewer}.
 * <ul>
 *   <li>Grand Alchemist: drinking a flask with another flask in the other hand drinks that one too, a charge from each.</li>
 * </ul>
 */
public final class AlchemyPerks {
    public static final String GRAND_ALCHEMIST = "alchemy.grand_alchemist";

    private AlchemyPerks() {}

    /** After {@code p} drank the flask in {@code hand}: a charged flask in the other hand goes down with it. */
    static void secondFlask(ServerPlayer p, InteractionHand hand) {
        if (!ExileSkills.has(p, GRAND_ALCHEMIST)) return;
        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(other.getItem() instanceof BrewItem b) || b.kind() != BrewKind.FLASK) return;
        AlchemyComponents.Brew brew = BrewItem.brew(other);
        if (brew == null || brew.charges() <= 0) return;
        AlchemyEffects.apply(p, brew, false);
        if (brew.stats().shared()) AlchemyEffects.share(p, brew);
        other.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
    }
}
