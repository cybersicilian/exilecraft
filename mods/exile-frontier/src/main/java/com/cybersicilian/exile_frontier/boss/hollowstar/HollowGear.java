package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.reach.StrikefieldsRule;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The gear the Reaches made that answers the Hollow Star (docs/bosses/20-hollow-star.md, the phase 1 table): Tensium
 * boots halve the Draw, a Pyrrhium lining halves Glassfall, a Grounding band halves Arc Chain, and a Prismium lens cuts
 * the Glare's dazzle from 60 ticks to 20. Each is an item tag the pack fills ({@code exile_frontier:hollow_star/...});
 * the smith can also fit matching soles or a lining to armour through an optional integration.
 */
public final class HollowGear {
    private static volatile Predicate<ItemStack> springSoles = stack -> false;
    private static volatile Predicate<ItemStack> lining = stack -> false;

    /** Register optional fittings without making the boss depend on a particular forging system. */
    public static void registerFittings(Predicate<ItemStack> soles, Predicate<ItemStack> heat) {
        springSoles = Objects.requireNonNull(soles);
        lining = Objects.requireNonNull(heat);
    }

    private HollowGear() {
    }

    static final TagKey<Item> DRAW_BOOTS = tag("draw_boots"), HEAT_LINING = tag("heat_lining"),
            GROUNDING = tag("grounding"), GLARE_LENS = tag("glare_lens");
    /** What the gear leaves of a blow, and how long a lens leaves the dazzle. */
    static final double HALF = 0.5;
    static final int DAZZLE = 60, DAZZLE_LENS = 20;

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ExileFrontier.id("hollow_star/" + name));
    }

    private static boolean named(ItemStack stack, String... words) {
        if (stack.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (String word : words) if (!path.contains(word)) return false;
        return true;
    }

    /** Tensium (spring steel) boots: the Draw on their wearer is halved. */
    public static boolean tensium(Player p) {
        ItemStack boots = p.getItemBySlot(EquipmentSlot.FEET);
        return !boots.isEmpty() && (boots.is(DRAW_BOOTS) || springSoles.test(boots));
    }

    /** A Pyrrhium lining in any piece of armour worn: Glassfall is halved. */
    public static boolean lined(Player p) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack worn = p.getItemBySlot(slot);
            if (!worn.isEmpty() && (worn.is(HEAT_LINING) || lining.test(worn))) return true;
        }
        return false;
    }

    /** A Grounding band carried (or the Strikefields' other groundings): Arc Chain is halved. */
    static boolean grounded(Player p) {
        if (p instanceof ServerPlayer sp && StrikefieldsRule.isGrounded(sp)) return true;
        return carries(p, GROUNDING, "grounding");
    }

    /** A Prismium lens worn or carried: the dazzle lasts 20 ticks, not 60. */
    static boolean lens(Player p) {
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        return head.is(GLARE_LENS) || named(head, "prismium") || carries(p, GLARE_LENS, "prismium", "lens")
                || com.cybersicilian.exile_frontier.boss.prism.TintedLensItem.shaded(p); // the Long Noon's lens, set in a helmet (#3454)
    }

    private static boolean carries(Player p, TagKey<Item> tag, String... words) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(tag) || named(s, words)) return true;
        }
        return false;
    }
}
