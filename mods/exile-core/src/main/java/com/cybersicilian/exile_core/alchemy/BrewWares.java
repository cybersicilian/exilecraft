package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.gear.Wares;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Flasks, draughts and coatings made as goods (#755): a shop's offer or loot written in code asks {@link Wares} for
 * the item, and a brew item without a brew is an empty bottle. The default is its kind's earliest brew (lowest act,
 * then id), at its first grade on the water map, so what a shop sells early is what a player brews early. A flask
 * comes with that brew's charges. Before the alchemy tables load there is no brew to pick, and the plain item stands.
 */
final class BrewWares {
    private BrewWares() {}

    static void register() {
        Wares.register(BrewWares::make);
    }

    static Optional<ItemStack> make(Item item, int count) {
        if (!(item instanceof BrewItem brewItem)) return Optional.empty();
        BrewKind kind = brewItem.kind();
        return AlchemyTables.effects().stream()
                .filter(e -> e.kind() == kind)
                .min(Comparator.comparingInt(AlchemyTables.EffectSpec::act).thenComparing(AlchemyTables.EffectSpec::id))
                .map(spec -> {
                    int charges = kind == BrewKind.FLASK ? spec.charges() : 0;
                    ItemStack stack = new ItemStack(item, count);
                    stack.set(AlchemyRegistry.BREW.get(), new AlchemyComponents.Brew(kind.id(), "water",
                            List.of(new AlchemyComponents.BrewEffect(spec.id(), 1, 1f)), false, false, List.of(),
                            charges, charges, 0L));
                    return stack;
                });
    }
}
