package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.api.OffhandUse;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/** An item, with its components. */
public final class ItemThing implements Thing {
    private final ItemStack stack;
    private final long amount;
    private String key;

    private ItemThing(ItemStack one, long amount) {
        this.stack = one;
        this.amount = amount;
    }

    public static ItemThing of(ItemStack stack) { return new ItemThing(stack.copyWithCount(1), Math.max(1, stack.getCount())); }

    @Override
    public String key() {
        if (key == null) {
            String variant = Subtypes.of(stack);
            key = variant.isEmpty() ? family() : family() + " " + variant;
        }
        return key;
    }

    @Override
    public String family() { return id().toString(); }

    @Override
    public ResourceLocation id() { return BuiltInRegistries.ITEM.getKey(stack.getItem()); }

    @Override
    public Component name() { return stack.getHoverName(); }

    @Override
    public List<Component> tooltip() { return Screen.getTooltipFromItem(Minecraft.getInstance(), stack); }

    /** A short field instruction for things the player gathers, builds or works in the world.
     * Resolve through the active language on demand, including after a resource reload. */
    @Nullable
    public static Component source(ItemStack stack) {
        if (stack.isEmpty()) return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String key = "exile_core.ledger.source." + id.getNamespace() + "." + id.getPath();
        var notes = OffhandUse.notes(stack);
        if (notes.isEmpty()) return I18n.exists(key) ? Component.translatable(key) : null;
        var text = Component.empty();
        for (String note : notes) {
            if (!text.getSiblings().isEmpty()) text.append(" ");
            text.append(Component.translatable(note));
        }
        if (I18n.exists(key)) text.append(" ").append(Component.translatable(key));
        return text;
    }

    @Override
    public Stream<ResourceLocation> tags() { return stack.getTags().map(TagKey::location); }

    @Override
    public long amount() { return amount; }

    @Override
    public Thing times(long n) { return n == amount ? this : new ItemThing(stack, n); }

    @Override
    public void draw(GuiGraphics g, int x, int y) { g.renderItem(stack, x, y); }

    @Override
    public void drawAmount(GuiGraphics g, Font font, int x, int y) {
        g.renderItemDecorations(font, stack, x, y, amount == 1 ? "" : Thing.short_(amount));
    }

    @Override
    public void tip(GuiGraphics g, Font font, List<Component> more, int x, int y) {
        List<Component> lines = new ArrayList<>(tooltip());
        var note = source(stack);
        if (note != null) lines.add(note.copy().withStyle(ChatFormatting.AQUA));
        lines.addAll(more);
        g.renderTooltip(font, lines, stack.getTooltipImage(), stack, x, y);
    }

    @Override
    public ItemStack stack() { return stack.copyWithCount((int) Math.min(amount, stack.getMaxStackSize())); }

    @Override
    public boolean equals(Object o) { return o instanceof ItemThing t && t.amount == amount && t.key().equals(key()); }

    @Override
    public int hashCode() { return key().hashCode(); }
}
