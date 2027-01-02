package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import com.cybersicilian.exile_core.multiblock.form.FacadeItem;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.MountBook;
import com.cybersicilian.exile_core.multiblock.form.MountBook.Point;
import com.cybersicilian.exile_core.multiblock.form.PanelGrade;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Optional parts go on by hand. Their grades and controller limits are independent of the frame. */
record FittingRoute(MountBook.Kit kit, int route, PanelGrade grade, List<Mark> marks) {
    record Mark(Point point, ItemStack stack) {}
    static FittingRoute of(MountBook.Kit kit, int route, PanelGrade selected) {
        if (kit == null) return null;
        var grade = selected == null ? kit.grade() : selected;
        int at = Math.min(route,kit.routes().size());
        var marks = at==0 ? List.<Mark>of() : kit.routes().get(at-1).stream()
                .map(p -> new Mark(p,FacadeItem.stack(p.role(),grade))).toList();
        return new FittingRoute(kit,at,grade,marks);
    }

    /** Keep the alternatives and six fitting grades directly selectable on the same line. */
    void controls(LedgerCtx c, int y, IntConsumer pick, IntConsumer select) {
        int x=c.rx(), width=LedgerCtx.w();
        int slot=Math.min(25,width/10);
        for (int i=0; i<=kit.routes().size(); i++) {
            final int choice=i;
            var name=Component.translatableWithFallback("exile_core.ledger.frames.route_"+i,
                    switch(i) { case 1 -> "Fitting Route A"; case 2 -> "Fitting Route B"; default -> "Structure Only"; });
            boolean wired = i > 0 && kit.routes().get(i-1).stream().anyMatch(p -> p.role() == Role.SIGNAL);
            List<Component> tip=new ArrayList<>();
            tip.add(name);
            if (wired) tip.add(Component.translatableWithFallback("exile_core.ledger.frames.wire_hint",
                    "Signal Interface included. Keep the cable path clear."));
            if (i!=0) {
                for (var p:kit.routes().get(i-1)) tip.add(position(p,Component.translatable("exile_core.frame."+p.role().getSerializedName())));
                tip.add(Component.translatableWithFallback("exile_core.ledger.frames.manual_parts","Fit by hand. Leave the approach clear."));
            }
            stamp(c,x+slot*i,y,slot-2,i==route,Component.literal(i==0?"–":(i==1?"A":"B")+(wired?"•":"")),null,() -> pick.accept(choice),tip);
        }
        if (route==0) {
            var message=Component.translatableWithFallback("exile_core.ledger.frames.route_tip","Choose a fitting route");
            MultiblocksPage.fitted(c,x+slot*3,y,width-slot*3,message,FADED);
            return;
        }
        var grades=PanelGrade.values();
        for (int i=0; i<grades.length; i++) {
            final int choice=i;
            int left=x+width-(grades.length-i)*slot;
            var panel=FacadeItem.stack(Role.PANEL,grades[i]);
            var meaning=Component.translatableWithFallback("exile_core.ledger.frames.route_grade",
                    "Sample fitting grade. Mix grades freely.");
            stamp(c,left,y,slot-2,grade==grades[i],null,panel,() -> select.accept(choice),List.of(panel.getHoverName(),meaning));
        }
    }

    private static void stamp(LedgerCtx c,int x,int y,int w,boolean on,Component label,ItemStack stack,
                              Runnable action,List<Component> lines) {
        boolean hover=c.mouseX()>=x && c.mouseX()<x+w && c.mouseY()>=y && c.mouseY()<y+15;
        c.g().fill(x,y,x+w,y+15,on ? BRASS_DARK : hover ? PAPER_EDGE : PAPER_SHADE);
        LedgerInk.outline(c.g(),x,y,w,15,BRASS_DARK);
        if (on) c.g().fill(x+2,y+13,x+w-2,y+14,PAPER);
        if (label!=null) c.text(label,x+(w-c.font().width(label))/2,y+3,on ? PAPER : INK);
        if (stack!=null) FrameDiagram.icon(c.g(),stack,x+(w-12)/2,y+1,12);
        c.hot().add(x,y,w,15,action,lines);
    }

    private static Component position(Point p,Component name) {
        return Component.literal((p.x()+1)+" · "+(p.y()+1)+" · "+(p.z()+1)+" "+arrow(p.side())+" ").append(name);
    }

    private static String arrow(Direction side) {
        return switch (side) {
            case NORTH -> "↑";
            case SOUTH -> "↓";
            case EAST -> "→";
            default -> "←";
        };
    }

    List<Component> mark(LedgerCtx c,int left,int top,int cell,int x,int y,int z,List<Component> tip) {
        List<Component> result=null;
        for (var m:marks) {
            var p=m.point();
            if (x!=p.x() || y!=p.y() || z!=p.z()) continue;
            if (result==null) result=new ArrayList<>(tip);
            result.add(position(p,m.stack().getHoverName()));
            int a=left+cell/2, b=top+cell/2;
            int dx=p.side().getStepX(), dz=p.side().getStepZ();
            int px=a+dx*((cell-1)/2), py=b+dz*((cell-1)/2);
            int w=Math.max(1,cell/4);
            c.g().fill(px-Math.abs(dz)*w,py-Math.abs(dx)*w,px+Math.abs(dz)*w+1,py+Math.abs(dx)*w+1,INK);
            if (cell>=9) {
                c.g().fill(px-dx*2-1,py-dz*2-1,px-dx*2+2,py-dz*2+2,BRASS_DARK);
                c.g().fill(px-dx*2,py-dz*2,px-dx*2+1,py-dz*2+1,PAPER);
            }
        }
        return result==null ? tip : result;
    }
}
