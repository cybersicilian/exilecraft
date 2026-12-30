package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Fitted blocks live in the world. The hand and the open pack rows stay in the player's menu. */
final class StockDrawers {
    private final MachinePanel panel;
    private final Area sockets, pack;
    private final ProcessStrip.Selection cursor;
    private final CabinetInput input;
    private final BiConsumer<BlockPos,Component> locate;
    private final Runnable inspect;
    private final List<Component> legal;
    private final int pages;

    StockDrawers(MachinePanel panel,CabinetInput input,ProcessStrip.Selection cursor,
                 BiConsumer<BlockPos,Component> locate,Runnable inspect) {
        this.panel=panel;
        this.input=input;
        this.cursor=cursor;
        this.locate=locate;
        this.inspect=inspect;
        sockets=input.motion.layout.get("upgrades").area();
        pack=input.motion.layout.get("inventory").area();
        legal=panel.upgrades().accepts().stream().filter(c -> !example(c).isEmpty()).toList();
        pages=max(1,ceilDiv(panel.upgrades().slots(),4));
        cursor.page=min(cursor.page,pages-1);
    }

    private static ItemStack example(Component name) {
        var hover=name.getStyle().getHoverEvent();
        var show=hover==null?null:hover.getValue(HoverEvent.Action.SHOW_ITEM);
        return show==null?ItemStack.EMPTY:show.getItemStack();
    }

    boolean scroll(double x,double y,int by) {
        if (pages<=1 || !sockets.has(x,y)) return false;
        cursor.page=floorMod(cursor.page+by,pages);
        return true;
    }

    void draw(CabinetInk ink,List<Hit> hits,@Nullable Minecraft mc,@Nullable Inventory inventory) {
        upgrades(ink,hits);
        inventory(ink,hits,mc,inventory);
    }

    private void upgrades(CabinetInk ink,List<Hit> hits) {
        var u=panel.upgrades();
        var a=sockets;
        ink.die(CASE,a.x()-1,a.y()-2,a.w()+3,a.h()+4);
        var tag=new Area(a.x()+10,a.y()+2,a.w()-20,17);
        ink.die(TAG,tag);
        var label=tr("summary.grade",u.grade()).copy();
        if (pages>1) label.append("  "+(cursor.page+1)+"/"+pages);
        ink.text(label,tag.cx(),tag.cy()-.2,tag.w()-13,8.5,CREAM);
        var name=tr("upgrade.grade",u.grade(),u.fitted().size(),u.slots());
        hits.add(new Hit(tag,cell(tag,name,pages>1?tr("hardware.cycle"):tr("hardware.inspector"),
                pages>1?()->scroll(a.cx(),a.cy(),1):inspect),null,-1));
        if (u.slots()==0) {
            ink.die(BOOK,a.x()+4,a.y()+32,a.w()-8,35);
            ink.text(tr("hardware.integral"),a.cx(),a.y()+49,a.w()-25,8,MUTE);
            ink.text(tr("hardware.portCount",panel.ports().size()),a.cx(),a.y()+81,a.w()-12,8.3,LETTER);
            ink.text(tr("hardware.crew",panel.crew().stream().filter(h->h.on()).count()),a.cx(),a.y()+93,a.w()-12,8.3,LETTER);
            return;
        }
        int start=cursor.page*4;
        int shown=min(4,u.slots()-start);
        for(int i=0;i<shown;i++) {
            int x=shown%2==1 && i==shown-1?(int)a.cx()-19:a.x()+4+(i%2)*42;
            int y=a.y()+(shown<3?42:20+43*(i/2));
            var b=new Area(x,y,39,39);
            ink.die(SOCKET,b);
            int k=start+i;
            if(k<u.fitted().size()) {
                var f=u.fitted().get(k);
                double travel=input.motion.fitting(k);
                ink.item(f.block(),b.cx(),b.cy()-2.25*travel,27+2*travel,true,false);
                var caption=f.kind().copy();
                for(var q:f.effects()) caption.append(" · ").append(q.name()).append(" ").append(q.figure());
                var target=f.at();
                var hit=cell(b,caption,target==null?tr("hardware.inspector"):tr("action.show"),
                        target==null?inspect:()->locate.accept(target,f.kind())).withItem(f.block()).pointing(target);
                hits.add(new Hit(b,hit,null,-1));
            } else {
                int empty=k-u.fitted().size();
                boolean free=u.open()>empty;
                Component kind=legal.isEmpty()?tr("band.upgrades"):legal.get(empty%legal.size());
                var sample=example(kind);
                if (!free) ink.die(LOCK,b.cx()-7,b.cy()-8,14,16);
                else if (sample.isEmpty()) ink.die(EMPTY,b.cx()-11,b.cy()-11);
                else ink.item(sample,b.cx(),b.cy(),24,false,true);
                var entry=cell(b,kind,free?tr("upgrade.ghost"):tr("hardware.noSite"),
                        free?()->input.send.accept(new MachinePanels.Act(panel.at(),MachinePanels.GHOST,"",0)):inspect);
                hits.add(new Hit(b,entry.withItem(free?sample:ItemStack.EMPTY),null,-1));
            }
        }
    }

    private void inventory(CabinetInk ink,List<Hit> hits,Minecraft mc,Inventory inv) {
        ink.die(PACK,pack.x()-4,pack.y()-2,pack.w()+8,78);
        ink.die(BELT,pack.x()-4,pack.y()+77,pack.w()+8,33);
        if(inv==null) return;
        for(int row=0;row<4;row++) for(int col=0;col<9;col++) {
            int slot=row==3?col:9+row*9+col;
            int x=pack.x()+col*pack.w()/9,y=pack.y()+(row==3?80:row*25);
            int width=pack.x()+(col+1)*pack.w()/9-x;
            var b=new Area(x,y,width,row==3?27:25);
            boolean locked=mc!=null && mc.player!=null && InventoryLock.isLocked(mc.player,slot);
            boolean selected=slot==inv.selected;
            ink.die(selected?CHOSEN:TILE,b);
            if (locked) {
                ink.shade(LOCK,b.cx()-5,b.cy()-5,10,10,0xb6a18a,.66);
                hits.add(new Hit(b,cell(b,tr("hardware.locked"),null,null),null,-1));
                continue;
            }
            ink.item(inv.getItem(slot),b.cx(),b.cy(),row==3?22.9:21,true,false);
            if(row==3) ink.text(Integer.toString(col+1),x+4.5,y+4.5,5.5,6.3,LETTER);
            hits.add(new Hit(b,MachineBelt.tile(ink.font,inv,slot,mc),null,-1));
        }
    }
}
