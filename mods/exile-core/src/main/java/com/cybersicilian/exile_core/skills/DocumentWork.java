package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WritableBookContent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Documents carry their own ink. A tracing is stationery, never proof of the author's identity. */
public final class DocumentWork {
    private static final String TRACE = "traced_signature";
    private static final String INK = "exile_wet_ink";
    private static final int DRY = 60 * 20;

    private DocumentWork() {}

    public static ItemStack tracing(ItemStack sheet, ItemStack book) {
        var signed = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (!RoleMaterials.blankSheet(sheet) || !book.is(Items.WRITTEN_BOOK) || signed == null
                || signed.author().isBlank() || ShopPrice.marked(book)) return ItemStack.EMPTY;
        ItemStack result = sheet.copyWithCount(1);
        PerkAction.mark(result, TRACE, signed.author());
        result.set(DataComponents.CUSTOM_NAME, Component.translatable("item.exile_core.tracing", signed.author()));
        return result;
    }

    public static boolean traced(ItemStack sheet) {
        return RoleMaterials.writingSurface(sheet) && PerkAction.marked(sheet, TRACE) && !ShopPrice.marked(sheet);
    }

    /** Only the last nonblank page changed in this save can be lifted. Never duplicate page text in item tags. */
    public static void edited(ItemStack stack, WritableBookContent previous, long now) {
        var book = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if (!stack.is(Items.WRITABLE_BOOK) || book == null || book.equals(previous)) return;
        var stamp = new CompoundTag();
        for (int i = book.pages().size() - 1; i >= 0; --i) {
            var page = book.pages().get(i);
            if (page.raw().isBlank() || i < previous.pages().size() && page.equals(previous.pages().get(i))) continue;
            stamp.putInt("page", i);
            stamp.putLong("written", now);
            stamp.putInt("content", page.hashCode());
            break;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            if (stamp.isEmpty()) data.remove(INK);
            else data.put(INK, stamp);
        });
    }

    static int wetPage(ItemStack stack, long now) {
        if (!stack.is(Items.WRITABLE_BOOK)) return -1;
        var book = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
        var stamp = PerkAction.tag(stack).getCompound(INK);
        long elapsed = now - stamp.getLong("written");
        int i = stamp.getInt("page");
        if (book == null || !stamp.contains("written") || !stamp.contains("page") || !stamp.contains("content")
                || elapsed < 0 || elapsed >= DRY || i < 0 || i >= book.pages().size()) return -1;
        var page = book.pages().get(i);
        return !page.raw().isBlank() && page.hashCode() == stamp.getInt("content") ? i : -1;
    }

    static void tooltip(ItemTooltipEvent event) {
        if (event.getEntity() == null) return;
        int i = wetPage(event.getItemStack(), event.getEntity().level().getGameTime());
        if (i >= 0) event.getToolTip().add(Component.translatable("tooltip.exile_core.wet_page", i + 1));
    }

    static boolean canBlot(PerkAction c) {
        return c.o.is(Items.BREAD) && !ShopPrice.marked(c.o) && wetPage(c.h, c.now) >= 0;
    }

    static boolean blot(ItemStack stack, ItemStack bread, long now) {
        int i = wetPage(stack, now);
        if (i < 0 || !bread.is(Items.BREAD) || ShopPrice.marked(bread)) return false;
        var pages = new ArrayList<>(stack.get(DataComponents.WRITABLE_BOOK_CONTENT).pages());
        pages.set(i, Filterable.passThrough(""));
        stack.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(List.copyOf(pages)));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.remove(INK));
        bread.shrink(1);
        return true;
    }

    /** Copy the map reference or the next book generation, never other item payloads. */
    static ItemStack copy(ItemStack source, ItemStack sheet) {
        if (!RoleMaterials.blankSheet(sheet) || ShopPrice.marked(source)) return ItemStack.EMPTY;
        if (source.is(Items.WRITTEN_BOOK)) {
            var content = source.get(DataComponents.WRITTEN_BOOK_CONTENT);
            var next = content == null ? null : content.tryCraftCopy();
            if (next == null) return ItemStack.EMPTY;
            var book = new ItemStack(Items.WRITTEN_BOOK);
            book.set(DataComponents.WRITTEN_BOOK_CONTENT, next);
            return book;
        }
        if (!source.is(Items.FILLED_MAP) || !source.has(DataComponents.MAP_ID)) return ItemStack.EMPTY;
        var map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, source.get(DataComponents.MAP_ID));
        if (source.has(DataComponents.MAP_COLOR)) map.set(DataComponents.MAP_COLOR, source.get(DataComponents.MAP_COLOR));
        if (source.has(DataComponents.MAP_DECORATIONS))
            map.set(DataComponents.MAP_DECORATIONS, source.get(DataComponents.MAP_DECORATIONS));
        return map;
    }

    static boolean copy(PerkAction c) {
        ItemStack result = copy(c.h, c.o);
        if (result.isEmpty()) return false;
        c.o.shrink(1);
        PerkAction.give(c.p, result);
        ExileXp.awardFirst(c.p, Skill.named("forgery"), 4.0, "copyist");
        Cue.done(c.l, c.p.blockPosition());
        return true;
    }
}
