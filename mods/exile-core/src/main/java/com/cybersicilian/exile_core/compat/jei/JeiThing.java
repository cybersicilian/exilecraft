package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.recipes.FluidThing;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.rendering.IIngredientRenderContext;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** A thing of a kind another mod made up (a chemical, an energy, a mana): drawn and named as its mod says. */
record JeiThing<T>(IIngredientManager manager, ITypedIngredient<T> typed, long amount) implements Thing {
    /** Whatever JEI holds, as the Ledger looks it up. */
    static Thing of(IIngredientManager manager, ITypedIngredient<?> typed) {
        if (typed.getIngredient() instanceof ItemStack stack) return ItemThing.of(stack);
        if (typed.getIngredient() instanceof FluidStack stack) return FluidThing.of(stack);
        return made(manager, typed);
    }

    private static <T> JeiThing<T> made(IIngredientManager manager, ITypedIngredient<T> typed) {
        long n = manager.getIngredientHelper(typed.getType()).getAmount(typed.getIngredient());
        return new JeiThing<>(manager, typed, Math.max(1, n));
    }

    /** A thing as JEI holds it; empty when JEI will not take it. */
    static Optional<? extends ITypedIngredient<?>> typed(IIngredientManager manager, Thing t) {
        if (t instanceof JeiThing<?> j) return Optional.of(j.typed);
        if (!t.stack().isEmpty()) return manager.createTypedIngredient(VanillaTypes.ITEM_STACK, t.stack(), false);
        if (!t.fluid().isEmpty()) return manager.createTypedIngredient(NeoForgeTypes.FLUID_STACK, t.fluid(), false);
        return Optional.empty();
    }

    private IIngredientHelper<T> helper() { return manager.getIngredientHelper(typed.getType()); }

    private IIngredientRenderer<T> renderer() { return manager.getIngredientRenderer(typed.getType()); }

    @Override
    public String key() { return typed.getType().getUid() + ":" + helper().getUid(typed, UidContext.Recipe); }

    @Override
    public ResourceLocation id() { return helper().getResourceLocation(typed.getIngredient()); }

    @Override
    public Component name() { return Component.literal(helper().getDisplayName(typed.getIngredient())); }

    @Override
    public List<Component> tooltip() {
        Minecraft mc = Minecraft.getInstance();
        TooltipFlag flag = mc.options.advancedItemTooltips ? TooltipFlag.ADVANCED : TooltipFlag.NORMAL;
        return renderer().getTooltip(typed.getIngredient(), Item.TooltipContext.of(mc.level), mc.player, flag);
    }

    @Override
    public Stream<ResourceLocation> tags() { return helper().getTagStream(typed.getIngredient()); }

    @Override
    public Thing times(long n) { return new JeiThing<>(manager, typed, n); }

    @Override
    public void draw(GuiGraphics g, int x, int y) { renderer().render(g, typed.getIngredient(), x, y, IIngredientRenderContext.ICON); }

    /** Its mod draws the amount, if it has one, with the picture. */
    @Override
    public void drawAmount(GuiGraphics g, Font font, int x, int y) {}

    @Override
    public boolean equals(Object o) { return o instanceof JeiThing<?> t && t.amount == amount && t.key().equals(key()); }

    @Override
    public int hashCode() { return key().hashCode(); }
}
