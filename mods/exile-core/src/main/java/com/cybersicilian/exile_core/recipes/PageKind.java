package com.cybersicilian.exile_core.recipes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A kind of recipe page: smelting, the stump, the pit kiln. Two with the same id are the same kind. */
public record PageKind(ResourceLocation id, Component title, Icon icon) {
    /** A 16 x 16 picture. */
    public interface Icon {
        void draw(GuiGraphics g, int x, int y);
    }

    /** A kind titled {@code recipe_kind.<ns>.<path>}. */
    public static PageKind of(ResourceLocation id, Icon icon) {
        return new PageKind(id, Component.translatable("recipe_kind." + id.getNamespace() + "." + id.getPath().replace('/', '.')), icon);
    }

    public static PageKind of(ResourceLocation id, Things icon) {
        return of(id, (g, x, y) -> { if (!icon.isEmpty()) icon.first().draw(g, x, y); });
    }

    @Override
    public boolean equals(Object o) { return o instanceof PageKind k && k.id.equals(id); }

    @Override
    public int hashCode() { return id.hashCode(); }
}
