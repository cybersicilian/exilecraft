package com.cybersicilian.exile_command.client;

import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import static com.cybersicilian.exile_command.client.TownDesk.*;

/** Only vanilla Use can place the block. The side rail leaves the hotbar, crosshair and compass free. */
final class CharterSite {
    private CharterSite() {}
    record Aim(String block, boolean clear, boolean dry, String use) {
        boolean ready() { return clear && dry; }
    }
    private static String text(String key,Object... args) { return t(key,args).getString(); }

    private static Line sight(String label, SurveyNotes.Sighting seen) {
        String title=text(label);
        if (seen==null) return new Line(title,"—",SOFT);
        String relative=text("near_"+seen.side().name().toLowerCase(Locale.ROOT));
        String full=seen.name().isBlank()?relative:seen.name()+" · "+relative;
        return Line.detail(title,full,relative,BLUE);
    }

    static Sheet describe(TownFrame b,String name,Aim aim,SurveyNotes.View seen,String key) {
        var rows=new ArrayList<Line>();
        if (aim!=null) {
            rows.add(new Line(text("ground"),aim.block(),TEXT));
            if (b.capacity()>4) {
                rows.add(new Line(text("clearance"),text(aim.clear()?"clear":"occupied"),aim.clear()?GREEN:ORANGE));
                rows.add(new Line(text("surface"),text(aim.dry()?"dry":"water"),aim.dry()?BLUE:ORANGE));
            } else {
                String site=aim.ready()?"clear_dry":!aim.dry()?"water":"occupied";
                rows.add(new Line(text("site_surface"),text(site),aim.ready()?GREEN:ORANGE));
            }
        }
        rows.add(sight("seen_wood",seen.wood()));
        rows.add(sight("seen_stone",seen.stone()));
        String action=aim==null?text("aim_ground"):!aim.dry()?text("choose_site"):
                !aim.clear()?text("clear_ground"):key;
        String note=aim==null || seen.wood()==null && seen.stone()==null?"look_hint":"site_hint";
        String heading=aim==null?"look_around":aim.ready() && action.equals(aim.use())?"place_ready":"choose_clearing";
        return new Sheet(name,text(heading),rows,text(note),action);
    }

    static void render(GuiGraphics g,Font f,int width,int height,String name,Aim aim,SurveyNotes.View seen) {
        var b=new TownFrame(width,height-(height>=230?34:27));
        int x=b.map();
        g.fill(x,0,width,b.top(),BLACK);
        g.fill(x,b.top()-1,width,b.top(),GOLD);
        int content=b.side()-b.pad()*2;
        int face = b.compact()?9:14;
        com.cybersicilian.exile_core.ui.client.dusk.CivicStyle.heading(g,f,text("survey"),x+b.pad(),
                (b.top()-face)/2,content,face,GOLD);
        String action="";
        if (aim!=null && aim.ready()) {
            action=text("place_charter",aim.use());
            if (f.width(action)>content-6) action=text("use_short",aim.use());
            if (f.width(action)>content-6) action=aim.use();
        }
        inspector(g,f,b,describe(b,name,aim,seen,action),-1,-1,0,-1,aim!=null && aim.ready());
    }
}
