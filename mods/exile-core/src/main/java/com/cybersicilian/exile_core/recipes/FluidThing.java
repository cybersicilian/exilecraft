package com.cybersicilian.exile_core.recipes;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** A fluid, its amount in millibuckets. */
public record FluidThing(FluidStack one, long amount) implements Thing {
    public static FluidThing of(FluidStack stack) { return new FluidThing(stack.copyWithAmount(1), stack.getAmount()); }

    @Override
    public boolean equals(Object o) { return o instanceof FluidThing f && f.amount == amount && f.key().equals(key()); }

    @Override
    public int hashCode() { return key().hashCode(); }

    @Override
    public String key() { return "fluid:" + id(); }

    @Override
    public ResourceLocation id() { return BuiltInRegistries.FLUID.getKey(one.getFluid()); }

    @Override
    public Component name() { return one.getHoverName(); }

    @Override
    public List<Component> tooltip() {
        if (amount <= 1) return List.of(name());
        return List.of(name(), Component.translatable("exile_core.recipes.mb", String.format("%,d", amount)).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Stream<ResourceLocation> tags() { return one.getTags().map(TagKey::location); }

    @Override
    public Thing times(long n) { return new FluidThing(one, n); }

    @Override
    public void draw(GuiGraphics g, int x, int y) {
        IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(one.getFluid());
        ResourceLocation still = look.getStillTexture(one);
        if (still == null) return;
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
        int c = look.getTintColor(one);
        RenderSystem.enableBlend();
        g.blit(x, y, 0, 16, 16, sprite, (c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f, 1f);
        RenderSystem.disableBlend();
    }

    /** A bucketful is the whole picture; how many millibuckets is in the tooltip. */
    @Override
    public void drawAmount(GuiGraphics g, Font font, int x, int y) {}

    @Override
    public FluidStack fluid() { return one.copyWithAmount((int) Math.min(amount, Integer.MAX_VALUE)); }
}
