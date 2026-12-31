package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile_command.net.DistrictNetwork;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.network.PacketDistributor;

/** Each button displays one server rank. A changed book invalidates input until it has been painted again. */
record ZoneRank(UUID town, DistrictTray.Shown area) {
    private static final WorkPriority[] RANKS={WorkPriority.FIRST, WorkPriority.NORMAL, WorkPriority.LAST, WorkPriority.OFF};
    private int current() { return area.view().priority(); }

    boolean submit(int rank) {
        int old=current();
        if (!WorkPriority.valid(old) || !WorkPriority.valid(rank) || !town.equals(DistrictTray.town())
                || DistrictTray.book().stream().noneMatch(d -> d == area) || Minecraft.getInstance().getConnection()==null)
            return false;
        if (old!=rank) PacketDistributor.sendToServer(new DistrictNetwork.Priority(town,area.view().id(),old,rank));
        return true;
    }

    static int edge(TownFrame b,int slot) {
        int room=b.side()-2*b.pad(),step=Math.clamp((room-44)/4,14,26);
        return b.width()-b.pad()-(RANKS.length-slot)*step;
    }

    static WorkPriority at(TownFrame b,double x) {
        for (int i=0;i<RANKS.length;i++) if (x>=edge(b,i) && x<edge(b,i+1)) return RANKS[i];
        return null;
    }

    int next() { return WorkPriority.fromNumber(current()).step(1).number; }

    void draw(GuiGraphics g, Font f, TownFrame b, int y, int h, int mx, int my, String name, String value) {
        int left=b.map()+b.pad(), room=edge(b,0)-left-2;
        String label=f.width(name)+6+f.width(value)<=room ? name+"  "+value : name;
        TownInk.label(g,f,f.width(label)>room ? TownDesk.t("rank").getString() : label,left,y+(h-9)/2,room,TownDesk.SOFT);
        for(int i=0;i<RANKS.length;i++) {
            int x=edge(b,i),right=edge(b,i+1);
            TownInk.priority(g,f,x,y,right-x,h,RANKS[i],true,current()==RANKS[i].number);
            if (my>=y && my<y+h && mx>=x && mx<right)
                g.fill(x+2,y+h-2,right-2,y+h-1,TownDesk.BLUE);
        }
    }
}
