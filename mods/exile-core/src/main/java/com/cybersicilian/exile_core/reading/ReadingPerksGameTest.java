package com.cybersicilian.exile_core.reading;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.lore.LoreBooks;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reading's Photographic Memory (#2140): a written book read with it is kept in the Ledger's library and reopens there. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ReadingPerksGameTest {
    private ReadingPerksGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void photographicMemoryKeepsABookReadForTheLedger(GameTestHelper h) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Ledger Test"), "Tester", 0,
                List.of(Filterable.passThrough(Component.literal("page one"))), true));
        ServerPlayer plain = MockPlayers.join(h, "reader_plain"), sharp = MockPlayers.join(h, "reader_sharp");
        try {
            ExileXp.of(sharp).progress().restorePerk(ReadingPerks.PHOTOGRAPHIC_MEMORY);
            ReadingPerks.remember(plain, book);
            ReadingPerks.remember(sharp, book);
            if (written(plain) != null) { h.fail("a book was kept without Photographic Memory"); return; }
            String id = written(sharp);
            if (id == null) { h.fail("Photographic Memory kept no book"); return; }
            if (!LoreBooks.open(sharp, id)) { h.fail("the kept book did not open from the Ledger"); return; }
            if (LoreBooks.open(plain, id)) { h.fail("someone who never read it opened the kept book"); return; }
            h.succeed();
        } finally {
            MockPlayers.leave(plain);
            MockPlayers.leave(sharp);
        }
    }

    /** The id of the first written book in this player's library row list, or null. */
    private static String written(ServerPlayer p) {
        ListTag rows = LoreBooks.writeLibrary(p);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            if (row.getString("id").startsWith(LoreBooks.WRITTEN)) return row.getString("id");
        }
        return null;
    }
}
