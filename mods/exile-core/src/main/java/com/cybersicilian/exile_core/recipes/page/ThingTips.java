package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The tooltip of a place on a recipe page: the thing showing, what else does as well, and the page's own words. */
public final class ThingTips {
    private static final int OTHERS = 6;

    private ThingTips() {}

    public static void draw(GuiGraphics g, Font font, Things things, boolean catalyst, List<Component> notes, int x, int y) {
        Thing t = things.shown();
        if (t == null) return;
        t.tip(g, font, lines(things, t, catalyst, notes), x, y);
    }

    public static List<Component> lines(Things things, Thing shown, boolean catalyst, List<Component> notes) {
        List<Component> out = new ArrayList<>();
        notes.forEach(n -> out.add(n.copy().withStyle(ChatFormatting.GOLD)));
        if (catalyst) out.add(Component.translatable("exile_core.recipes.not_used_up").withStyle(ChatFormatting.DARK_AQUA));
        int n = things.options().size();
        if (n > 1) {
            List<Thing> others = things.options().stream().filter(o -> o != shown).limit(OTHERS).toList();
            others.forEach(o -> out.add(Component.translatable("exile_core.recipes.or", o.name()).withStyle(ChatFormatting.DARK_GRAY)));
            if (n - 1 > others.size()) {
                out.add(Component.translatable("exile_core.recipes.or_more", n - 1 - others.size()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return out;
    }
}
