package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DocumentWorkGameTest {
    private DocumentWorkGameTest() {}

    @GameTest(template = "empty")
    public static void blotRespectsTheEditAndTheDryingTime(GameTestHelper h) {
        var book = new ItemStack(Items.WRITABLE_BOOK);
        var bread = new ItemStack(Items.BREAD, 2);
        var first = Filterable.passThrough("Old ink");
        var last = Filterable.passThrough("Afterword");
        var old = new WritableBookContent(List.of(first, Filterable.passThrough("Old line"), last));
        var next = new WritableBookContent(List.of(first, Filterable.passThrough("Correction"), last));
        book.set(DataComponents.WRITABLE_BOOK_CONTENT, old);
        h.assertTrue(!DocumentWork.blot(book, bread, 9), "an old book has no wet page");
        book.set(DataComponents.WRITABLE_BOOK_CONTENT, next);
        DocumentWork.edited(book, old, 10);
        DocumentWork.edited(book, next, 1209);
        h.assertTrue(!DocumentWork.blot(book, bread, 1210) && bread.getCount() == 2, "an unchanged save never rewets ink");
        book.set(DataComponents.WRITABLE_BOOK_CONTENT, old);
        DocumentWork.edited(book, next, 1300);
        h.assertTrue(DocumentWork.wetPage(book, 1301) == 1 && DocumentWork.blot(book, bread, 2499), "the middle page is wet");
        var clean = new WritableBookContent(List.of(first, Filterable.passThrough(""), last));
        h.assertTrue(book.get(DataComponents.WRITABLE_BOOK_CONTENT).equals(clean), "the other pages must be untouched");
        h.assertTrue(!DocumentWork.blot(book, bread, 2499) && bread.getCount() == 1, "lift once for one loaf");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void oneSheetCopiesOnlyTheDocument(GameTestHelper h) {
        var original = new ItemStack(Items.WRITTEN_BOOK);
        original.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Paths"),
                "Scout", 0, List.of(Filterable.passThrough(Component.literal("West"))), true));
        PerkAction.mark(original, "payload", "other");
        for (var material : List.of(Items.PAPER, RoleMaterials.PARCHMENT.get())) {
            var sheet = new ItemStack(material);
            var first = DocumentWork.copy(original, sheet);
            var second = DocumentWork.copy(first, sheet);
            h.assertTrue(first.get(DataComponents.WRITTEN_BOOK_CONTENT).generation() == 1
                    && !first.has(DataComponents.CUSTOM_DATA) && DocumentWork.copy(second, sheet).isEmpty(),
                    "keep the copy limit and leave extra contents with the original");
            var signed = DocumentWork.tracing(sheet, original);
            h.assertTrue(signed.is(material) && DocumentWork.traced(signed) && DocumentWork.copy(original, signed).isEmpty(),
                    "a tracing cannot be spent as blank stationery");
        }
        var p = MockPlayers.join(h, "copy_map");
        try {
            var sheet = new ItemStack(Items.PAPER, 2);
            var map = new ItemStack(Items.FILLED_MAP);
            var id = new MapId(1234);
            map.set(DataComponents.MAP_ID, id);
            p.setItemInHand(InteractionHand.MAIN_HAND, map);
            p.setItemInHand(InteractionHand.OFF_HAND, sheet);
            h.assertTrue(DocumentWork.copy(new PerkAction(p)) && sheet.getCount() == 1, "spend a single blank sheet");
            int maps = p.getInventory().items.stream().filter(s -> id.equals(s.get(DataComponents.MAP_ID)))
                    .mapToInt(ItemStack::getCount).sum();
            h.assertTrue(maps == 2, "both maps point at the original survey");
            sheet.set(DataComponents.CUSTOM_NAME, Component.literal("Receipt"));
            h.assertTrue(!DocumentWork.copy(new PerkAction(p)) && !sheet.isEmpty(), "never spend an annotated sheet");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
