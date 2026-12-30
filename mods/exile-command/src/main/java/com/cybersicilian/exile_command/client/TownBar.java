package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.client.TownPage.Tab;
import com.cybersicilian.exile_command.net.TownView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The same title strip stays in place when the player changes views. */
final class TownBar {
    private static final Item[] FIGURES = {Items.PLAYER_HEAD, Items.WHITE_BED, Items.CAKE, Items.SHIELD, Items.REDSTONE};
    private static final String[] METRICS = {"population", "spare", "mood", "safe", "treasury"};
    private TownBar() {}

    static void header(GuiGraphics g, Font font, TownGrid grid, TownView.Figures f, int cx, int cy, int mouseX, int mouseY) {
        g.fill(cx, cy, cx + grid.width(), cy + TownGrid.HEAD - 1, BED);
        int unit = (grid.width() - 80) / 5;
        int[] nums = {f.people(), f.freeBeds(), f.mood(), f.safety()};
        int tx = cx;
        boolean over = mouseY >= cy && mouseY < cy + TownGrid.HEAD;
        for (int i = 0; i < FIGURES.length; i++) {
            int span = i == 4 ? unit + 12 : unit;
            int color = i < 2 ? INK : i == 4 ? GOLD : tone(nums[i]);
            String amount = i == 4 ? TownPage.formatBeads(f.treasury()) : nums[i] < 0 ? "?" : Integer.toString(nums[i]);
            var figure = i == 4 ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_commons", "garnet_bead"))
                    .orElse(FIGURES[i]) : FIGURES[i];
            icon(g, figure, tx + 9, cy + 8);
            label(g, font, amount, tx + 18, cy + 4, span - 20, color);
            if (over && mouseX >= tx && mouseX < tx + span) g.renderComponentTooltip(font,
                    List.of(word(METRICS[i], i == 4 ? f.treasury() : nums[i] < 0 ? "?" : nums[i])), mouseX, mouseY);
            tx += span;
        }
        Component tier = f.tier().isEmpty() ? Component.translatable("town_page.exile_command.no_town")
                : Component.translatable("layers.exile_command.tier_name." + f.tier());
        icon(g, Items.BELL, tx + 8, cy + 8);
        label(g, font, tier.getString(), tx + 16, cy + 4, cx + grid.width() - tx - 18, GOLD);
        if (over && mouseX >= tx && mouseX < cx + grid.width() && !f.tier().isEmpty()) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable("layers.exile_command.tier",
                    Component.translatable("layers.exile_command.tier_name." + f.tier())));
            if (!f.next().isEmpty()) {
                tip.add(Component.translatable("layers.exile_command.next_tier",
                        Component.translatable("layers.exile_command.tier_name." + f.next())));
                if (f.lacksPeople() > 0) tip.add(Component.translatable("layers.exile_command.lacks_people", f.lacksPeople()));
                for (String lack : f.lacks()) {
                    tip.add(Component.translatable("layers.exile_command.lacks_feature",
                            Component.translatable("layers.exile_command.feature." + lack)));
                }
            }
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    private static Item symbol(Tab tab) {
        return switch (tab) {
            case CAMP -> Items.CAMPFIRE;
            case WORKS -> Items.BRICKS;
            case WORKERS -> Items.LEATHER_HELMET;
            case JOBS -> Items.WRITABLE_BOOK;
            case GOODS -> Items.CHEST;
            case STATIONS -> Items.CRAFTING_TABLE;
            case ROOMS -> Items.OAK_DOOR;
            case ZONES -> Items.MAP;
        };
    }

    static void tabs(GuiGraphics g, Font font, TownGrid grid, Tab active, int cx, int y, int mx, int my) {
        int n = Tab.values().length;
        int hover = my >= y && my < y + TownGrid.TABS ? grid.tabAt(mx - cx, n) : -1;
        for (var tab : Tab.values()) {
            int i = tab.ordinal(), x = cx + grid.tab(i, n), w = grid.tab(i + 1, n) - grid.tab(i, n);
            boolean selected = tab == active;
            g.fill(x, y, x + w - 1, y + TownGrid.TABS, selected ? SELECT : i == hover ? HEAD : BED);
            if (selected) g.fill(x, y + TownGrid.TABS - 2, x + w - 1, y + TownGrid.TABS, GOLD);
            var title = Component.translatable("town_page.exile_command.tab." + tab.id);
            String text = title.getString();
            if (font.width(text) + 18 > w) {
                String shortName = word("short." + tab.id).getString();
                if (font.width(shortName) + 18 <= w || font.width(text) > w - 4) text = shortName;
            }
            int length = font.width(text);
            if (length + 18 <= w) {
                icon(g, symbol(tab), x + (w - length) / 2 - 1, y + 8);
                label(g, font, text, x + (w - length) / 2 + 7, y + 4, length, selected ? GOLD : INK);
            } else if (length <= w - 4) g.drawCenteredString(font, text, x + w / 2, y + 4, selected ? GOLD : INK);
            else icon(g, symbol(tab), x + w / 2, y + 8);
            if (i == hover) g.renderComponentTooltip(font, List.of(title, word("tab." + tab.id)), mx, my);
        }
    }
}
