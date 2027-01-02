package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.body.GeigerCounterItem;
import com.cybersicilian.exile_core.lockpick.LockItems;
import com.cybersicilian.exile_core.rockhound.AssayKitItem;
import com.cybersicilian.exile_core.skills.HearthPerks;
import com.cybersicilian.exile_core.skills.SalvageWork;
import com.cybersicilian.exile_core.wiring.Wiring;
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
        String use = offhand(stack);
        if (use == null) return I18n.exists(key) ? Component.translatable(key) : null;
        var note = Component.translatable("exile_core.ledger.offhand." + use);
        return I18n.exists(key) ? note.append(" ").append(Component.translatable(key)) : note;
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> TONGS =
            net.minecraft.tags.ItemTags.create(ResourceLocation.fromNamespaceAndPath("exile_tinkers", "forging/tongs"));

    @Nullable
    private static String offhand(ItemStack stack) {
        if (stack.is(TONGS)) return "tongs";
        if (stack.is(Wiring.WRENCHES)) return "wrench";
        if (LockItems.isPick(stack)) return "pick";
        if (stack.getItem() instanceof AssayKitItem) return "assay";
        if (stack.getItem() instanceof GeigerCounterItem) return "geiger";
        if (HearthPerks.chisel(stack)) return "chisel";
        if (SalvageWork.hammer(stack)) return "hammer";
        return null;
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
