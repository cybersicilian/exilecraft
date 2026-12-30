package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Field reading and single-page transfers. Preserve every other entry, including curses. */
final class BookWork {
    private BookWork() {}

    static boolean canSeal(PerkAction c) {
        return c.h.getCount() == 1 && FieldObjects.mayStrip(c.p, c.h) &&
                (marked(c.h,"seal") || !ShopPrice.marked(c.h)
                        && !EnchantmentHelper.getEnchantmentsForCrafting(c.h).isEmpty());
    }

    static boolean seal(PerkAction c) {
        boolean release = marked(c.h, "seal");
        mark(c.h, "seal", release ? "" : Characters.id(c.p).toString());
        return c.say(release ? "Seal released" : "Sealed");
    }

    static boolean spines(PerkAction c) {
        List<Component> lines = new ArrayList<>();
        for (var book : FieldObjects.items(c)) {
            lines.add(book.getHoverName());
            var entries = EnchantmentHelper.getEnchantmentsForCrafting(book);
            for (var h : entries.keySet()) {
                lines.add(Component.literal("  · ").append(Enchantment.getFullname(h, entries.getLevel(h))));
            }
        }
        if (lines.isEmpty()) return c.say("∅");
        Cue.read(c.p, lines);
        return true;
    }

    private static List<Holder<Enchantment>> pages(ItemStack book) {
        return EnchantmentHelper.getEnchantmentsForCrafting(book).keySet().stream()
                .filter(h -> !h.is(EnchantmentTags.CURSE))
                .sorted(java.util.Comparator.comparing(h -> h.getRegisteredName())).toList();
    }

    /** An empty target reads the bookmark. Index may skip incompatible or already known pages. */
    static Holder<Enchantment> selected(ItemStack book, ItemStack target) {
        var choices = pages(book);
        var marked = read(book, "dog");
        var on = EnchantmentHelper.getEnchantmentsForCrafting(target);
        Holder<Enchantment> first = null;
        for (var h : choices) {
            if (!target.isEmpty() && (!h.value().canEnchant(target) || on.getLevel(h) != 0 ||
                    !EnchantmentHelper.isEnchantmentCompatible(on.keySet(), h))) continue;
            if (marked.equals(h.getRegisteredName())) return h;
            if (first == null) first = h;
        }
        return first;
    }

    static boolean dogEar(PerkAction c) {
        var pages = pages(c.h);
        if (pages.isEmpty()) return false;
        var entries = EnchantmentHelper.getEnchantmentsForCrafting(c.h);
        if (c.block && EnchantingPerks.arcanaBench(c.s)) {
            if (!c.edit() || c.o.getCount() != 1 || !FieldObjects.mayStrip(c.p,c.o) || c.o.is(Items.ENCHANTED_BOOK)) return false;
            var h = selected(c.h, c.o);
            String requested = read(c.h, "dog");
            if (h == null || !requested.isEmpty() && !requested.equals("1") && !requested.equals(h.getRegisteredName())) return false;
            EnchantmentHelper.updateEnchantments(c.o, m -> m.set(h, entries.getLevel(h)));
            var rest = EnchantmentHelper.updateEnchantments(c.h, m -> m.removeIf(other -> other.equals(h)));
            if (rest.isEmpty()) c.p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOOK));
            else mark(c.h, "dog", "");
            return true;
        }
        int i = marked(c.h, "dog") ? pages.indexOf(selected(c.h, ItemStack.EMPTY)) + 1 : 0;
        var choice = pages.get(i % pages.size());
        mark(c.h, "dog", choice.getRegisteredName());
        c.p.displayClientMessage(Enchantment.getFullname(choice, entries.getLevel(choice)), true);
        return true;
    }
}
