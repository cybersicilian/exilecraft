package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The Zoologist's verb ({@code exile_commons:buy_critters}), a Sell Critter button: buys a caught critter. Hold one of the
 * {@code items} (a jar or a cage) with a creature in it and they keep the creature, give the container back empty
 * and pay {@code copper} from the town treasury, up to {@code per_day} a day for the town. A container holds a
 * creature when it carries an item component about one (its id mentions a mob or an entity), as Supplementaries'
 * jars and cages do; a jar of honey is not a critter.
 */
final class BuyCritters implements Verb {
    @Override
    public Component press(Context c) {
        ItemStack held = c.holding(s -> c.spec().items().contains(BuiltInRegistries.ITEM.getKey(s.getItem())) && holdsCreature(s));
        if (held.isEmpty()) return Component.translatable("exile_commons.verb.buy_critters.bring");
        String key = c.tally(false);
        if (c.used(key) >= Math.max(1, c.spec().perDay())) return Component.translatable("exile_commons.verb.buy_critters.full");
        if (!Verbs.payFromTreasury(c, Verbs.price(c, c.spec().copper()))) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return Component.translatable("exile_commons.verb.buy_critters.broke");
        }
        c.use(key);
        ItemStack empty = new ItemStack(held.getItem());
        held.shrink(1);
        if (!c.player().addItem(empty)) c.player().drop(empty, false);
        Cue.done(c.level(), c.entity().blockPosition());
        return Component.translatable("exile_commons.verb.buy_critters.thanks");
    }

    static boolean holdsCreature(ItemStack stack) {
        for (var part : stack.getComponentsPatch().entrySet()) {
            if (part.getValue().isEmpty()) continue;
            ResourceLocation type = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(part.getKey());
            String path = type == null ? "" : type.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("mob") || path.contains("entity") || path.contains("critter")) return true;
        }
        return false;
    }
}
