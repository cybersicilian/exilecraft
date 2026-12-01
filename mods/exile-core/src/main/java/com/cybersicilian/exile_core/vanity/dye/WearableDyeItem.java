package com.cybersicilian.exile_core.vanity.dye;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A wearable dye: a small vial whose look is a {@link DyeKind} ({@code exile_core:dye_kind}) or a {@link DyeBlend}
 * ({@code exile_core:dye_blend}). Worn in a dye slot, it changes how that row is drawn; it colours no block or item and
 * is never used up. Its name is the kind's (a blend's names its colours), its tooltip the look in a word or two.
 */
public class WearableDyeItem extends Item {
    public WearableDyeItem(Properties props) { super(props); }

    public static ItemStack of(Holder<DyeKind> kind) {
        ItemStack s = new ItemStack(Dyes.WEARABLE_DYE.get());
        s.set(Dyes.KIND.get(), kind);
        return s;
    }

    public static ItemStack blend(List<Integer> colours) {
        ItemStack s = new ItemStack(Dyes.WEARABLE_DYE.get());
        s.set(Dyes.BLEND.get(), new DyeBlend(colours));
        return s;
    }

    @Nullable
    public static Holder<DyeKind> kind(ItemStack s) {
        Holder<DyeKind> k = s.get(Dyes.KIND.get());
        return k != null && k.isBound() ? k : null;
    }

    @Nullable
    public static DyeBlend blendOf(ItemStack s) { return s.get(Dyes.BLEND.get()); }

    /** The colour the vial's liquid shows (0xRRGGBB): the kind's first, the blend's first, else a clear grey. */
    public static int liquid(ItemStack s) {
        Holder<DyeKind> k = kind(s);
        if (k != null) return k.value().colour(0);
        DyeBlend b = blendOf(s);
        return b != null ? b.colours().get(0) : 0xC8D0D8;
    }

    @Override
    public Component getName(ItemStack stack) {
        Holder<DyeKind> k = kind(stack);
        if (k != null) return Component.literal(k.value().name());
        DyeBlend b = blendOf(stack);
        if (b == null) return super.getName(stack);
        List<Component> names = new ArrayList<>();
        for (int c : b.colours()) names.add(colourName(c));
        return Component.translatable("item.exile_core.wearable_dye.blend", ComponentUtils.formatList(names, Component.literal(", ")));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        Holder<DyeKind> k = kind(stack);
        DyeProgram program = k != null ? k.value().program() : blendOf(stack) != null ? DyeProgram.BLEND : null;
        if (program == null) return;
        String look = k != null && k.value().reads().isPresent()
                ? "exile_core.dye.reads." + k.value().reads().get().getSerializedName()
                : "exile_core.dye.program." + program.getSerializedName();
        lines.add(Component.translatable(look).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.dye.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** A plain dye's name for its texture colour, or the hex for any other colour. */
    private static Component colourName(int rgb) {
        for (DyeColor c : DyeColor.values()) {
            if ((c.getTextureDiffuseColor() & 0xFFFFFF) == rgb) return Component.translatable("color.minecraft." + c.getName());
        }
        return Component.literal(String.format(Locale.ROOT, "#%06x", rgb));
    }
}
