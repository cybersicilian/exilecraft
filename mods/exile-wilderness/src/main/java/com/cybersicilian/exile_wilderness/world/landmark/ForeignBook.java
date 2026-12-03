package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.tongue.Hearing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;

/** Opens marked written books through the same reader as Core's lore books. */
final class ForeignBook {
    private ForeignBook() {}

    static boolean open(ServerPlayer player, ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (data == null || book == null) return false;
        CompoundTag tag = data.copyTag();
        String tongue = tag.getString("exile_wilderness:tongue");
        if (tongue.isEmpty()) return false;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(book.title().raw()));
        lines.add(Component.literal("by " + book.author()));
        book.pages().forEach(page -> lines.add(page.raw()));
        String identity = tongue + ":" + tag.getCompound(Charting.TAG).getLong("from") + ":" + book.title().raw();
        Words.read(player, lines, Hearing.page(player, tongue, identity), 2 + tag.getInt("exile_wilderness:plain_pages"));
        return true;
    }
}
