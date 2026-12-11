package org.thecelestialworkshop.celestisynth.api.item;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import org.thecelestialworkshop.celestisynth.common.registry.CSItems;

/**
 * The celestial weapon a stack wields (exilecraft #1454). Upstream asked each held stack for its own item
 * ({@code instanceof CSWeapon}, {@code instanceof SolarisItem}); another mod's item can now wield one of the eight
 * weapons too, by joining the item tag {@code celestisynth:wielded_as/<weapon>}. Exile Tinkers' celestial prefabs do:
 * each is a Tinkers tool that lends its use, ticks and blows to the Celestisynth item it is drawn as, so the skills,
 * the held passives (Solaris's fire immunity, Breezebreaker's leap) and the mid-skill locks see a Tinkers-built weapon
 * as theirs. Every check on a held weapon goes through {@link #of}.
 */
public final class CSWeapons {
    private record Wielded(TagKey<Item> tag, DeferredItem<Item> weapon) {
    }

    private static final List<Wielded> WIELDED = List.of(
            wielded("solaris", CSItems.SOLARIS),
            wielded("crescentia", CSItems.CRESCENTIA),
            wielded("breezebreaker", CSItems.BREEZEBREAKER),
            wielded("poltergeist", CSItems.POLTERGEIST),
            wielded("aquaflora", CSItems.AQUAFLORA),
            wielded("rainfall_serenity", CSItems.RAINFALL_SERENITY),
            wielded("frostbound", CSItems.FROSTBOUND),
            wielded("keres", CSItems.KERES));

    private CSWeapons() {
    }

    /** The Celestisynth weapon {@code stack} wields: the item whose tag it carries, else its own item. */
    public static Item of(ItemStack stack) {
        Item own = stack.getItem();
        if (own instanceof CSWeapon || stack.isEmpty()) {
            return own;
        }
        for (Wielded w : WIELDED) {
            if (stack.is(w.tag())) {
                return w.weapon().get();
            }
        }
        return own;
    }

    private static Wielded wielded(String weapon, DeferredItem<Item> item) {
        return new Wielded(ItemTags.create(ResourceLocation.fromNamespaceAndPath("celestisynth", "wielded_as/" + weapon)), item);
    }
}
