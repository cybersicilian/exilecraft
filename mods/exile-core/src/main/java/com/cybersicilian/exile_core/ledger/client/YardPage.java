package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.service.YardArchive;
import com.cybersicilian.exile_core.multiblock.service.YardGuide;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A service attachment is a pattern behind an observer. It has no controller,
 * print action, build order, projected site or copy of the player's inventory. */
final class YardPage implements FrameDiagram.Inlay {
    private final Map<ResourceLocation,YardGuide> guides = new HashMap<>();
    private YardGuide guide;
    private FrameDiagram diagram;
    private int act, count, layer;
    private boolean high, mounted;
    private Component min, max;
    private List<Component> modules, grades;
    private ItemStack cap;
    private int[] courses;
    private YardStrip strip;

    void accept(List<YardGuide> rows) {
        close();
        guides.clear();
        for (var g : rows) guides.put(g.host(),g);
    }

    void close() { guide = null; diagram = null; strip = null; }
    boolean open() { return guide != null; }

    YardGuide match(FrameGuide machine) {
        return guides.isEmpty() ? null : guides.get(YardArchive.family(machine));
    }

    void toggle(FrameGuide host, YardGuide row) {
        if (open()) { close(); return; }
        guide = row;
        act = host.act();
        high = false;
        count = layer = 0;
        min = dimensions(guide.size(0));
        max = dimensions(guide.size(guide.maximum()));
        mounted = com.cybersicilian.exile_core.multiblock.form.FrameDrawings.modular(host.id())
                || com.cybersicilian.exile_core.multiblock.form.RetrofitPlans.is(host.id());
        cap = mounted ? YardStrip.coupler(guide,"primitive")
                : new ItemStack(BuiltInRegistries.BLOCK.get(guide.modules().getFirst()));
        var tips = new ArrayList<Component>();
        tips.add(Component.literal(guide.name()));
        if (mounted) {
            tips.add(cap.getHoverName());
            tips.add(tr("frames.yard_mount"));
            tips.add(tr("frames.yard_grades"));
        } else {
            for (var id : guide.modules()) tips.add(FrameDiagram.nameOf(id.toString()));
            tips.add(tr("frames.yard_legacy"));
        }
        modules = FrameMaterials.withSource(cap,tips);
        build();
    }

    private static Component dimensions(YardGuide.Size s) {
        return tr("frames.size",s.width(),s.depth(),s.height());
    }

    private void build() {
        var frame = guide.diagram(act,count,high);
        layer = Math.min(layer,frame.height()-1);
        diagram = new FrameDiagram(frame,this);
        strip = mounted ? YardStrip.mounted(guide) : YardStrip.project(guide, count, high);
        courses = new int[frame.depth()];
        for (var s : guide.spots()) if (s.course() <= count)
            courses[frame.depth()-s.out()] = s.course();
        if (guide.high().isEmpty()) return;
        var tile = diagram.tiles.get(guide.role());
        var tips = new ArrayList<Component>();
        tips.add(tr(high ? "frames.yard_high" : "frames.yard_low"));
        boolean useful = mounted || guide.ratings().isEmpty() || guide.ratings().stream().anyMatch(r -> r.upgrade(count));
        tips.add(tr(useful ? "frames.yard_swap" : "frames.yard_same"));
        for (var id : guide.high()) tips.add(FrameDiagram.nameOf(id.toString()));
        grades = List.copyOf(tips);
        var parts = new ArrayList<>(tile.tip());
        parts.addAll(1,grades);
        diagram.tiles.put(guide.role(),new FrameDiagram.Tile(tile.label(),tile.icon(),List.copyOf(parts)));
    }

    boolean scroll(double delta,boolean shift) {
        int step = -(int)Math.signum(delta);
        if (shift) setCount(Math.clamp(count+step,0,guide.maximum()));
        else layer = Math.clamp(layer+step,0,diagram.frame.height()-1);
        return true;
    }

    private void setCount(int n) {
        if (n == count) return;
        count = n;
        build();
    }

    void draw(LedgerCtx c, int y) {
        int x = c.rx(), width = w();
        var size = dimensions(guide.size(count));
        FrameDiagram.icon(c.g(),cap,x,y,15);
        int available = width - 41;
        String name = guide.name();
        int pixels = c.font().width(name);
        if (pixels > available) {
            int budget = 5*available/4;
            if (pixels > budget) name = c.font().plainSubstrByWidth(name, budget - c.font().width("…")) + "…";
            MultiblocksPage.fitted(c, x+17, y+1, available, Component.literal(name), INK);
        } else c.text(Component.literal(name), x+17, y+3, INK);
        c.hot().add(x,y,width-22,15,LedgerRecipes.making(cap),modules);
        y += 18;
        int right = x + width;
        int room = width - (guide.high().isEmpty() ? 0 : 22);
        int limit = guide.maximum();
        String prefix = limit > 0 ? "+" + count + "/" + limit + "   " : "";
        var caption = Component.literal(prefix).append(size);
        boolean stacked = !prefix.isEmpty() && c.font().width(caption) > room - 41;
        if (stacked) {
            MultiblocksPage.fitted(c,x,y,width,size,BRASS_DARK);
            y += 13;
            caption = Component.literal("+" + count + "/" + limit);
        }
        MultiblocksPage.stepper(c,x,y,room,caption,count,limit+1,this::setCount);
        int margin = limit == 0 ? 0 : 20;
        var tips = new ArrayList<Component>();
        tips.add(size);
        if (limit > 0) {
            tips.add(tr("frames.yard_range",min,max));
            tips.add(tr("frames.yard_courses",count,limit));
        }
        c.hot().add(x+margin,y,room-2*margin,13,null,tips);
        if (!guide.high().isEmpty()) {
            var tile = diagram.tiles.get(guide.role());
            int at = right - 19;
            c.g().fill(at,y-1,right,y+14,high ? BRASS_DARK : PAPER_SHADE);
            LedgerInk.outline(c.g(),at,y-1,19,15,BRASS_DARK);
            FrameDiagram.icon(c.g(),tile.icon(),at+1,y,12);
            diamond(c,at+14,y+6,high ? PAPER : INK,high);
            c.hot().add(at,y-1,19,15,() -> { high = !high; build(); },grades);
        }
        y += 16;
        y += strip.draw(c, x, y, width);
        var f = diagram.frame;
        MultiblocksPage.stepper(c,x,y,width,tr("frames.layer",layer+1,f.height()),layer,f.height(),n -> layer=n);
        diagram.draw(c,layer,y+16,c.bottom());
    }

    @Override public Component edge() { return tr(mounted ? "frames.mount_edge" : "frames.yard_edge"); }

    @Override public void mark(LedgerCtx c,int x,int y,int cell,int row,char key) {
        int n=courses[row];
        if (n > 0) {
            int stripe = Math.max(1,Math.min(3,cell/8));
            c.g().fill(x,y,x+cell-1,y+stripe,RESONANT);
            for(int i=1;i<n && 3*i<cell-1;i++) c.g().fill(x+3*i,y,x+3*i+1,y+stripe,PAPER);
        }
        if (key == guide.role() && cell >= 10) {
            int cx=x+cell-4, cy=y+cell-4;
            c.g().fill(cx-2,cy-2,cx+3,cy+3,PAPER);
            diamond(c,cx,cy,BRASS_DARK,high);
        }
    }

    private static void diamond(LedgerCtx c,int x,int y,int ink,boolean filled) {
        for(int dy=-2;dy<=2;dy++) {
            int r=2-Math.abs(dy);
            c.g().fill(x-r,y+dy,x+r+1,y+dy+1,ink);
            if(!filled && r>0)c.g().fill(x-r+1,y+dy,x+r,y+dy+1,PAPER);
        }
    }
}
