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
record MaterialBar(Row row, String preferred, int center, int y, boolean charter) {
    MaterialBar(Row row,String preferred,int center,int y) {
        this(row,preferred,center,y,false);
    }
    static MaterialBar planning(Row row,String preferred,int width,int bottom) {
        return new MaterialBar(row,preferred,width/2,bottom-21,true);
    }
    private static final int BILL = 264, GAP = 3;
    private boolean pair() { return row.options().stream().anyMatch(Timber::masonry); }
    private int slots() { return row.species().size() + (pair() ? 3 : 1); }

    /** Put the estimate beside the tools when possible. Otherwise use the one-site hint line. */
    record Layout(PlanningShelf tools, int billX, int billY, boolean folded) {
        static Layout fit(int center, int y, int n) {
            int room = center * 2 - 12;
            int step = Math.min(18, room / n);
            boolean fold = n * step + GAP + BILL > room;
            int x = center - (n * step + (fold ? 0 : GAP + BILL)) / 2;
            return new Layout(new PlanningShelf(x, y, n, step, 18, 0),
                    fold ? center - BILL / 2 : x + n * step + GAP, fold ? y + 19 : y, fold);
        }

        boolean bill(double mx, double my) {
            return mx >= billX && mx < billX + BILL && my >= billY && my < billY + (folded ? 14 : 18);
        }
    }

    Layout layout() {
        if (!charter) return Layout.fit(center,y,slots());
        int count=slots();
        int step=Math.min(22,(center*2-12)/count);
        var tools=new PlanningShelf(6,y,count,step,18,0);
        return new Layout(tools,0,0,true);
    }
    int hit(double x, double my) { return layout().tools().hit(x, my); }

    private static final int LEGEND=184;
    private boolean legend(PlanningShelf tools) { return charter && tools.right()+5+LEGEND<=2*center-6; }
    boolean contains(double x, double my, boolean showBill) {
        var b = layout();
        var tools=b.tools();
        if (tools.contains(x,my)) return true;
        if (charter) return legend(tools) && my>=y && my<y+18 && x>=tools.right()+5 && x<tools.right()+5+LEGEND;
        return showBill && b.bill(x,my);
    }

    String value(int i) {
        if (i < 0 || i >= slots()) return preferred;
        if (i == 0) return "";
        var selected = row.material(preferred);
        if (pair() && i <= 2) return style(i == 2);
        return species(row.species().get(i - (pair() ? 3 : 1)));
    }

    /** Do not change species silently when that species has only one wall style. */
    String style(boolean stone) {
        var selected = row.material(preferred);
        for (var t : row.options()) if (t.species().equals(selected.species()) && t.masonry() == stone) return t.wood();
        return preferred;
    }

    String species(String name) {
        var selected = row.material(preferred);
        String any = preferred;
        for (var t : row.options()) if (t.species().equals(name)) {
            if (t.masonry() == selected.masonry()) return t.wood();
            any = t.wood();
        }
        return any;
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

    private static void estimate(GuiGraphics g, Font f, int x, int y, FieldGlyph sign, int need, int ground) {
        sign.center(g, x + 6, y);
        boolean shortfall = need > ground;
        label(g, f, need + " / " + ground, x + 15, y - 5, 65, shortfall ? WARN : INK);
        int n = need == 0 ? 100 : Math.clamp(ground * 100L / need, 0, 100);
        meter(g, x + 15, y + 4, 62, n, shortfall ? WARN : GREEN);
        if (shortfall) PlanningShelf.shortage(g, x + 88, y + 3);
    }

    void render(GuiGraphics g, Font f, int mx, int my, boolean showBill, boolean locked) {
        var selected = row.material(preferred);
        var b = layout();
        var shelf = b.tools();
        int hover = locked ? -1 : shelf.hit(mx, my);
        var list = row.species();
        boolean walls = pair();
        for (int i = 0; i < shelf.slots(); i++) {
            boolean style = walls && (i == 1 || i == 2);
            String species = i == 0 || style ? "" : list.get(i - (walls ? 3 : 1));
            boolean current = i == 0 ? preferred.isBlank() : style ? (i == 2) == selected.masonry()
                    : selected.species().equals(species);
            shelf.slot(g, i, current, i == hover);
            int mid = shelf.left(i) + shelf.step() / 2;
            if (i == 0) FieldGlyph.SURVEY.center(g,mid,y+9);
            else if (style) (i==1 ? FieldGlyph.TIMBER_FRAME : FieldGlyph.STONE_WALL).center(g,mid,y+9);
            else icon(g,log(species),mid,y+9);
        }
        String pick = hover >= 0 ? value(hover) : preferred;
        if (legend(shelf)) {
            String keys = TownDesk.t(walls?"wall_keys":"timber_keys").getString();
            int x=shelf.right()+5;
            g.fill(x,y,x+LEGEND,y+18,BG);
            label(g,f,keys,x+6,y+5,LEGEND-10,DIM);
        } else if (!charter && showBill) {
            var t = row.material(pick);
            int x = b.billX(), cy = b.billY() + (b.folded() ? 7 : 9);
            g.fill(x, b.billY(), x + BILL, cy * 2 - b.billY(), BG);
            label(g, f, CampTab.text("material_ratio").getString(), x + 4, cy - 4, 77, GOLD);
            estimate(g, f, x + 82, cy, FieldGlyph.PINE, t.logs(), t.standing());
            estimate(g, f, x + 173, cy, FieldGlyph.PICK, t.stone(), t.quarry());
        }
        if (hover >= 0 || !charter && showBill && b.bill(mx, my)) g.renderComponentTooltip(f, tip(pick), mx, my);
    }
}
