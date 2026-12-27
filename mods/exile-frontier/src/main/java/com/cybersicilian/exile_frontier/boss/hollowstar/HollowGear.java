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

    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static boolean fits(Player p, EquipmentSlot slot, ItemStack stack) {
        return !stack.isEmpty() && p.getEquipmentSlotForItem(stack) == slot;
    }

    private static boolean springs(Player p, ItemStack boots) {
        return fits(p, EquipmentSlot.FEET, boots) && (boots.is(DRAW_BOOTS) || springSoles.test(boots));
    }

    private static boolean lines(Player p, EquipmentSlot slot, ItemStack worn) {
        return fits(p, slot, worn) && (worn.is(HEAT_LINING) || lining.test(worn));
    }

    /** Tensium (spring steel) boots: the Draw on their wearer is halved. */
    public static boolean tensium(Player p) {
        return springs(p, p.getItemBySlot(EquipmentSlot.FEET));
    }

    /** One or more correctly worn linings halve direct Glassfall once. Ignition is independent. */
    public static boolean lined(Player p) {
        for (EquipmentSlot slot : ARMOUR) {
            if (lines(p, slot, p.getItemBySlot(slot))) return true;
        }
        return false;
    }

    /** The same gates used by the fight, captured without changing equipment. */
    public record Protection(boolean draw, boolean heat, boolean arc, boolean glare) {}

    public static Protection protection(Player player) {
        return new Protection(tensium(player), lined(player), grounded(player), lens(player));
    }

    public enum Change { NONE, GAIN, KEEP, LOSE, SPARE }

    public record Comparison(Change draw, Change heat) {
        private static final Comparison NONE = new Comparison(Change.NONE, Change.NONE);
    }

    static Change delta(boolean old, boolean next, boolean elsewhere) {
        if (next && elsewhere) return Change.SPARE;
        if (next) return old ? Change.KEEP : Change.GAIN;
        if (old) return elsewhere ? Change.KEEP : Change.LOSE;
        return Change.NONE;
    }

    /** Project a single natural-slot replacement. Reuse the same gates as the fight. Never equip or change a stack. */
    public static Comparison compare(Player player, ItemStack candidate) {
        if (candidate.isEmpty()) return Comparison.NONE;
        EquipmentSlot slot = player.getEquipmentSlotForItem(candidate);
        if (slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST
                && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) return Comparison.NONE;
        ItemStack old = player.getItemBySlot(slot);
        Change draw = slot == EquipmentSlot.FEET ? delta(springs(player, old), springs(player, candidate), false) : Change.NONE;
        boolean before = lines(player, slot, old), after = lines(player, slot, candidate);
        boolean elsewhere = false;
        if (before || after) {
            for (EquipmentSlot other : ARMOUR) {
                if (other != slot && lines(player, other, player.getItemBySlot(other))) {
                    elsewhere = true;
                    break;
                }
            }
        }
        return new Comparison(draw, delta(before, after, elsewhere));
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
