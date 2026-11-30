package com.cybersicilian.exile_tinkers.gunsmith;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;

/**
 * A built gun's name, from its parts, in its rarity's colour: {@code [prefix] [house] <gun>}, e.g. "Snub Kickwell
 * Flintlock". The prefix is the barrel's form word, or the stock's when the barrel has none; the house is the lock's.
 * A relic part names the whole gun instead ({@code <relic key>.name}, given the gun's own name). Set as the stack's
 * {@code item_name}, so a name given at an anvil still wins.
 */
public final class GunNames {
    private GunNames() {
    }

    public static Component name(Item gun, GunBuild build) {
        Component base = gun.getDescription();
        int color = build.rarity().color;
        Optional<GunForms.Spec> relic = build.relic();
        if (relic.isPresent()) {
            return Component.translatable(relic.get().key() + ".name", base).withColor(color);
        }
        List<Component> words = new ArrayList<>();
        prefix(build).ifPresent(p -> words.add(Component.translatable(p.key())));
        build.house().ifPresent(h -> words.add(Component.translatable(h.key())));
        words.add(base);
        MutableComponent name = Component.empty();
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) {
                name.append(" ");
            }
            name.append(words.get(i));
        }
        return name.withColor(color);
    }

    private static Optional<GunForms.Spec> prefix(GunBuild build) {
        Optional<GunForms.Spec> barrel = build.barrel().spec();
        return barrel.isPresent() ? barrel : build.stock().spec();
    }
}
