package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.StampNetwork.Row;
import com.cybersicilian.exile_command.net.StampNetwork.Timber;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import static com.cybersicilian.exile_command.client.TownInk.*;

/** One click for any timber, one to swap walls, compass to follow the survey. */
record MaterialBar(Row row, String preferred, int center, int y) {
    static final int STEP = 18;
    private boolean pair() { return row.options().stream().anyMatch(Timber::masonry); }
    private int slots() { return row.species().size() + (pair() ? 3 : 1); }
    private int left() { return center - slots() * STEP / 2; }

    int hit(double x, double my) {
        if (my < y || my >= y + STEP || x < left() || x >= left() + slots() * STEP) return -1;
        return (int) ((x - left()) / STEP);
    }

    String value(int i) {
        if (i < 0 || i >= slots()) return preferred;
        if (i == 0) return "";
        var selected = row.material(preferred);
        if (pair() && i <= 2) return row.choose(selected.species(), i == 2);
        return row.choose(row.species().get(i - (pair() ? 3 : 1)), selected.masonry());
    }

    private static Item log(String species) {
        var key = ResourceLocation.tryParse("minecraft:" + species + "_log");
        return key == null ? Items.OAK_LOG : BuiltInRegistries.ITEM.get(key);
    }

    List<Component> tip(String pick) {
        var t = row.material(pick);
        return List.of(CampTab.text(pick.isBlank() ? "suggested" : "material", log(t.species()).getDescription(),
                        CampTab.text(t.masonry() ? "masonry" : "timber_frame")),
                CampTab.text("material_bill", t.logs(), t.stone()),
                CampTab.text("material_survey", t.standing(), t.quarry()),
                CampTab.text("material_keys"));
    }

    void render(GuiGraphics g, Font f, int mx, int my) {
        var selected = row.material(preferred);
        int hover = hit(mx, my);
        var list = row.species();
        boolean walls = pair();
        int n = slots();
        int start = left();
        for (int i = 0; i < n; i++) {
            int x = start + i * STEP;
            boolean style = walls && (i == 1 || i == 2);
            String species = i == 0 || style ? "" : list.get(i - (walls ? 3 : 1));
            boolean current = i == 0 ? preferred.isBlank() : style ? (i == 2) == selected.masonry()
                    : selected.species().equals(species);
            var item = i == 0 ? Items.COMPASS : style ? i == 1 ? Items.OAK_PLANKS : Items.COBBLESTONE_STAIRS : log(species);
            g.fill(x, y, x + STEP, y + STEP, hover == i ? SELECT : BED);
            icon(g, item, x + 9, y + 9);
            if (current || hover == i) g.renderOutline(x, y, STEP, STEP, current ? GOLD : INK);
            if (current) g.fill(x + 5, y + STEP - 3, x + STEP - 5, y + STEP - 1, GOLD);
        }
        if (hover >= 0) g.renderComponentTooltip(f, tip(value(hover)), mx, my);
    }
}
