package com.cybersicilian.exile_command.client;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import static com.cybersicilian.exile_command.client.TownDesk.*;

/** The layer choice belongs to this charter. A brush, a material visit or Fit only reveals it temporarily. */
final class CharterMap {
    private Boolean choice;
    private ZoneFrame returnView;
    private TownFrame drawn;
    private boolean drawnSwitch;

    void invalidate() { drawn=null; }
    void reset() { invalidate(); choice=null; returnView=null; }
    boolean fitted() { return returnView!=null; }
    boolean shows(boolean preferred,boolean forced) {
        return forced || fitted() || (choice==null ? preferred : choice);
    }
    void choose(boolean show) {
        choice=show;
        TownInk.announce(List.of(t(show?"zones_on":"zones_off")));
    }

    boolean fit(TownFrame b) {
        boolean restore=fitted();
        if (restore) {
            TacticalView.frame(returnView);
            returnView=null;
        } else {
            var plots=DistrictTray.book().stream().map(DistrictTray.Shown::plot).toList();
            var fit=ZoneFrame.charter(plots,b,TownCamera.SURVEY_SCALE);
            if (fit==null) return false;
            returnView=TacticalView.frame();
            TacticalView.frame(fit);
        }
        TownInk.announce(List.of(t(restore?"restore":"fit")));
        return true;
    }

    void turn(boolean reverse) {
        var pose=TownCamera.turn(TacticalView.frame(),reverse ? -1 : 1);
        TacticalView.frame(pose);
        TownInk.announce(List.of(t("turned",Math.round(pose.yaw()))));
    }

    /** The gold needle is geographic north and follows manual Q/E turns. */
    void compass(GuiGraphics g,Font f,TownFrame b,int mx,int my) {
        int l=b.turnX(),top=b.top()+b.pad(),w=b.turnWidth();
        boolean hot=b.turnButton(mx,my);
        g.fill(l,top,l+w,top+18,hot?SELECTED:BLACK);
        g.renderOutline(l,top,w,18,hot?GOLD:STROKE);
        int x=l+10,y=top+9;
        var pose=TacticalView.frame();
        double yaw=Math.toRadians(pose.yaw());
        double dx=Math.sin(yaw),dy=Math.cos(yaw)*Math.sin(Math.toRadians(pose.pitch()));
        double length=Math.hypot(dx,dy);
        for (int i=-5;i<=5;i++) {
            int px=x+(int)Math.round(dx*i/length),py=y+(int)Math.round(dy*i/length);
            boolean head=i>=3;
            g.fill(px-1,py-1,px+1,py+1,i<0?STROKE:head?GOLD:TEXT);
            if(i==3)g.fill(px-2,py-2,px+2,py+2,GOLD);
        }
        TownInk.label(g,f,"V",l+21,top+5,9,TEXT);
        if (w>32) TownInk.label(g,f,t("turn_view").getString(),l+34,top+5,w-37,TEXT);
        if (hot) g.renderComponentTooltip(f,List.of(t("turn_tip"),t("turn_fine")),mx,my);
    }

    boolean zoomAt(TownFrame b,double x,double y) { return drawn==b && b.fitButton(x,y); }
    boolean layersAt(TownFrame b,double x,double y) { return drawn==b && drawnSwitch && b.layerButton(x,y); }
    void draw(GuiGraphics g, Font f, TownFrame b, int mx, int my, boolean allowSwitch, boolean visible) {
        drawn=b;
        drawnSwitch=allowSwitch;
        int x=b.pad(), y=b.top()+b.pad(), width=b.fitWidth();
        boolean hot=b.fitButton(mx,my);
        g.fill(x,y,x+width,y+18,hot?SELECTED:BLACK);
        g.renderOutline(x,y,width,18,hot || fitted()?GOLD:STROKE);
        ZoneSurvey.symbol(g,x+10,y+9,fitted(),GOLD);
        TownInk.label(g,f,"F",x+21,y+5,9,TEXT);
        if (!b.compact()) TownInk.label(g,f,t(fitted()?"restore":"fit").getString(),x+32,y+5,width-34,TEXT);
        if (hot) g.renderComponentTooltip(f,List.of(t(fitted()?"restore_tip":"fit_tip")),mx,my);
        if (!allowSwitch) return;
        x=b.layerX();
        width=b.layerWidth();
        hot=b.layerButton(mx,my);
        g.fill(x,y,x+width,y+18,hot?SELECTED:BLACK);
        g.renderOutline(x,y,width,18,visible || hot ? GOLD:STROKE);
        TownPlan.Choice.ZONES.icon(g,x+10,y+9);
        if (visible) g.fill(x+5,y+15,x+16,y+16,GOLD);
        TownInk.label(g,f,"L",x+21,y+5,9,TEXT);
        var action=t(visible?"hide_land":"show_land");
        if (!b.compact() && f.width(action.getString())<=width-34)
            TownInk.label(g,f,action.getString(),x+32,y+5,width-34,TEXT);
        if (hot) g.renderComponentTooltip(f,List.of(action,t(visible?"zones_on":"zones_off")),mx,my);
    }
}
