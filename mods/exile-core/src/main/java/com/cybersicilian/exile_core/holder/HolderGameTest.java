package com.cybersicilian.exile_core.holder;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Holders keep each thing whole and one kind apiece (docs/holders.md): letters from two senders fold into two
 * bundles, each letter comes back out with its pages, and a lone letter stays loose.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HolderGameTest {
    private HolderGameTest() {}

    static ItemStack letter(String from, String title, String text) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), from, 0,
                List.of(Filterable.passThrough(Component.literal(text))), true));
        return book;
    }

    @GameTest(template = "empty")
    public static void lettersFoldIntoOneBundleASender(GameTestHelper h) {
        NonNullList<ItemStack> inv = NonNullList.withSize(36, ItemStack.EMPTY);
        inv.set(0, letter("Maren", "Rent", "The rent is due."));
        inv.set(1, letter("Maren", "Rent again", "Still due."));
        inv.set(2, letter("Odo", "Hello", "Come by the mill."));
        Holders.fold(Holders.types(h.getLevel().registryAccess()), inv);
        ItemStack bundle = inv.get(0);
        if (!bundle.is(Holders.LETTER_BUNDLE.get())) { h.fail("Maren's letters should fold into a bundle, got " + bundle); return; }
        if (!inv.get(1).isEmpty()) { h.fail("the second letter should be in the bundle"); return; }
        if (!inv.get(2).is(Items.WRITTEN_BOOK)) { h.fail("Odo's lone letter should stay loose"); return; }
        HolderLines c = HolderItem.lines(bundle);
        if (c.lines().size() != 2) { h.fail("two different letters are two lines, got " + c.lines().size()); return; }
        ItemStack first = new HolderLines.Mutable(c, x -> 16).takeSelected(1);
        WrittenBookContent w = first.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (w == null || !w.author().equals("Maren") || !w.title().raw().equals("Rent")) h.fail("the first letter should come back whole, got " + w);
        else h.succeed();
    }
}
