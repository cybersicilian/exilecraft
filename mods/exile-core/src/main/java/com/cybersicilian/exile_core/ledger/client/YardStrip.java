package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.multiblock.service.YardGuide;
import com.cybersicilian.exile_core.multiblock.service.YardRating;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A shared ruler per core. The thin mark is the module without a yard.
 * The double stop means the consumer cannot use any more of this effect. */
record YardStrip(List<Reading> readings) {
    record Reading(ItemStack icon, Component number, double bare, double current,
                   boolean full, List<Component> detail) {}

    static ItemStack coupler(YardGuide guide,String age) {
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core",
                age+"_mounted_yard_"+guide.host().getPath());
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** A direct build buys one assembly. Each icon opens the actual grade's recipe.
     * The old per-core effect values belong exclusively to the earlier service arm. */
    static YardStrip mounted(YardGuide guide) {
        var entries=new ArrayList<Reading>();
        for (var age:List.of("primitive","brass","bronze","steel","cobalt","duratium")) {
            var icon=coupler(guide,age);
            if (icon.isEmpty()) continue;
            var tips=new ArrayList<Component>();
            tips.add(icon.getHoverName());
            tips.add(tr("frames.yard_mount"));
            if (guide.host().toString().equals("hbm:rbmk")) tips.add(tr("frames.diagnostic_bank"));
            if (guide.host().toString().equals("exile_core:greenhouse")) tips.add(tr("frames.thermal_bed"));
            entries.add(new Reading(icon,Component.empty(),0,0,false,FrameMaterials.withSource(icon,tips)));
        }
        return new YardStrip(List.copyOf(entries));
    }

    static YardStrip project(YardGuide guide, int count, boolean high) {
        var entries = new ArrayList<Reading>();
        for (var r : guide.ratings()) {
            var icon = new ItemStack(BuiltInRegistries.BLOCK.get(r.core()));
            var amount = r.at(count, high);
            var unit = r.measure();
            var value = unit.figure(amount);
            boolean full = r.capped(count, high);
            var tip = new ArrayList<Component>();
            tip.add(FrameDiagram.nameOf(r.core().toString()));
            tip.add(tr("frames.yard_effect", unit.title(r.ceiling()), unit.figure(r.bare()), value));
            if (full) {
                tip.add(tr("frames.yard_limit"));
            } else {
                int next = r.next(count, high);
                if (next >= 0) tip.add(tr("frames.yard_next", next, unit.figure(r.at(next, high))));
                if (!high && r.upgrade(count)) tip.add(tr("frames.yard_improved", unit.figure(r.at(count, true))));
            }
            tip.add(tr("frames.yard_projection"));
            double ceiling = r.ceiling() == 0 ? 1 : r.ceiling();
            entries.add(new Reading(icon, Component.literal(value), r.bare()/ceiling,
                    amount/ceiling, full, List.copyOf(tip)));
        }
        return new YardStrip(List.copyOf(entries));
    }

    int draw(LedgerCtx c, int x, int y, int width) {
        int size = readings.size();
        if (size == 0) return 0;
        int margin = Math.max(0, (width - 88 * size)/2);
        int span = width - 2 * margin;
        for (int i = 0; i < size; i++) {
            var row = readings.get(i);
            int l = x + margin + span*i/size, r = x + margin + span*(i+1)/size;
            int area = r - l;
            boolean focus = c.mouseX() >= l && c.mouseX() < r && c.mouseY() >= y && c.mouseY() < y + 14;
            if (focus) c.g().fill(l, y, r, y+14, PAPER_SHADE);
            if (i > 0 && area >= 22) c.g().fill(l, y+2, l+1, y+12, PAPER_EDGE);
            int iconSize = Math.min(12, area-3);
            int space = area - 19;
            boolean recipe = row.icon().getItem() instanceof com.cybersicilian.exile_core.multiblock.form.FrameTool;
            boolean numerical = !recipe && space > 0 && 4*c.font().width(row.number()) <= 5*space;
            int anchor = numerical ? l+2 : l+(area-iconSize)/2;
            if (!row.icon().isEmpty()) FrameDiagram.icon(c.g(), row.icon(), anchor, y, iconSize);
            else MultiblocksPage.fitted(c, anchor, y-1, iconSize, Component.literal(Integer.toString(i+1)), INK);
            if (numerical) MultiblocksPage.fitted(c, l+15, y-1, space, row.number(), INK);
            if (!recipe) drawScale(c, l+2, r-2, y+12, row);
            c.hot().add(l, y, area, 14, recipe ? LedgerRecipes.making(row.icon()) : null, row.detail());
        }
        return 16;
    }

    private static void drawScale(LedgerCtx c, int a, int b, int y, Reading row) {
        int span = b - a;
        c.g().fill(a, y, b, y+2, PAPER_EDGE);
        int start = a + (int)Math.round(span * row.bare());
        int end = a + (int)Math.round(span * row.current());
        if (start > a) c.g().fill(a, y, start, y+2, BRASS_DARK);
        if (end > start) c.g().fill(start, y, end, y+2, RESONANT);
        if (start > a && start < b-2) c.g().fill(start-1, y-2, start, y+2, INK);
        if (row.full()) {
            c.g().fill(b-3, y-2, b-2, y+2, INK);
            c.g().fill(b-2, y, b-1, y+2, PAPER);
            c.g().fill(b-1, y-2, b, y+2, INK);
        }
    }
}
