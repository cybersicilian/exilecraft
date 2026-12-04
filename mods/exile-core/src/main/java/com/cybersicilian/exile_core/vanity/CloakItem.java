package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.StringRepresentable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * A cloak: a banner cut to be worn on the back, in the vanity cape place. Its look is two components it shares with
 * banners and shields, {@code base_color} and {@code banner_patterns}, so the loom designs it (on the banner first); its
 * {@link Cut} is its own, changed with shears in the crafting grid ({@link CloakCutRecipe}).
 */
public class CloakItem extends Item {
    /** How a cloak is cut: how wide and how long its cloth hangs, as a share of the banner's flag (1.25 by 2.5 blocks). */
    public enum Cut implements StringRepresentable {
        CAPE(0.5f, 0.4f), SHORT(0.5f, 0.24f), LONG(0.5f, 0.52f), MANTLE(0.56f, 0.14f), WIDE(0.62f, 0.42f);

        public static final Codec<Cut> CODEC = StringRepresentable.fromEnum(Cut::values);
        public final float width, length;

        Cut(float width, float length) {
            this.width = width;
            this.length = length;
        }

        public Cut next() { return values()[(ordinal() + 1) % values().length]; }

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Cut>> CUT = COMPONENTS.registerComponentType("cloak_cut",
            b -> b.persistent(Cut.CODEC).networkSynchronized(ByteBufCodecs.VAR_INT.map(i -> Cut.values()[Math.floorMod(i, Cut.values().length)], Cut::ordinal)));

    public CloakItem(Properties props) { super(props); }

    static void init(IEventBus modBus) { COMPONENTS.register(modBus); }

    public static Cut cut(ItemStack s) { return s.getOrDefault(CUT.get(), Cut.CAPE); }

    /** A plain cloak of colour {@code c}. */
    public static ItemStack of(DyeColor c) {
        ItemStack s = new ItemStack(Vanity.CLOAK.get());
        s.set(DataComponents.BASE_COLOR, c);
        return s;
    }

    public static DyeColor color(ItemStack s) { return s.getOrDefault(DataComponents.BASE_COLOR, DyeColor.WHITE); }

    public static BannerPatternLayers patterns(ItemStack s) {
        return s.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("color.minecraft." + color(stack).getName()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.vanity.cut." + cut(stack).getSerializedName()).withStyle(ChatFormatting.GRAY));
        for (BannerPatternLayers.Layer l : patterns(stack).layers()) lines.add(l.description().copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.vanity.cloak_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
