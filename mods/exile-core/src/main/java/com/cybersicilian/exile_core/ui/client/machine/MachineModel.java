package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.client.FormedMasterRenderer;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Orthographic table model. World-oriented part offsets and the rotated baked body use the same camera. */
final class MachineModel {
    @FunctionalInterface interface Body { boolean draw(GuiGraphics g, float phase, boolean moving); }
    private final BlockPos origin;
    private final int facing;
    private final List<BlockPos> positions;
    private final Body body;
    private final ItemStack controller;
    private final MachineSketch fallback;
    private final Quaternionf camera = new Quaternionf();
    private final Vector3f center = new Vector3f();
    private float units;
    private int turn;
    private int pinned = -1;
    private MachinePanel.Port hovering;

    static MachineModel create(@Nullable Minecraft mc,MachinePanel panel) {
        if (mc!=null && mc.level!=null && mc.level.isLoaded(panel.at())) {
            if (mc.level.getBlockEntity(panel.at()) instanceof FormedMasterBlockEntity be)
                return new MachineModel(panel,be.rotation(),be.originals().keySet(),
                        (g,t,moving) -> FormedMasterRenderer.inset(be,g,t,moving),ItemStack.EMPTY);
            var item=new ItemStack(mc.level.getBlockState(panel.at()).getBlock());
            return new MachineModel(panel,0,List.of(BlockPos.ZERO),null,item);
        }
        return new MachineModel(panel,0,List.of(BlockPos.ZERO),null,ItemStack.EMPTY);
    }

    MachineModel(MachinePanel panel,int facing,Collection<BlockPos> cells,Body body,ItemStack controller) {
        origin=panel.at();
        this.facing=facing;
        this.body=body;
        this.controller=controller;
        var blocks=new ArrayList<>(cells);
        if (blocks.isEmpty()) blocks.add(BlockPos.ZERO);
        fallback=new MachineSketch(panel,blocks);
        // Do not compress a whole machine into a dot for a distant portal or a remote job.
        int extent=blocks.stream().mapToInt(b -> b.distManhattan(BlockPos.ZERO)).max().orElse(0);
        for (var p:panel.ports()) if (p.at().distManhattan(origin)<=extent+1 || body==null && p.at().distManhattan(origin)<32)
            blocks.add(p.at().subtract(origin));
        this.positions=List.copyOf(blocks);
        project();
    }

    private void project() {
        camera.rotationX((float)toRadians(26)).rotateY((float)toRadians(-34+90*(facing+turn)));
        var lo=new Vector3f(Float.POSITIVE_INFINITY);
        var hi=new Vector3f(Float.NEGATIVE_INFINITY);
        var v=new Vector3f();
        for (var p:positions) {
            camera.transform(v.set(p.getX()+.5f,p.getY()+.5f,p.getZ()+.5f));
            lo.min(v); hi.max(v);
        }
        center.set(lo).add(hi).mul(.5f);
        units=95f/max(hi.x-lo.x+1.43f,hi.y-lo.y+1.56f);
    }

    Vector3f point(BlockPos pos) {
        var p=pos.subtract(origin);
        return camera.transform(new Vector3f(p.getX()+.5f,p.getY()+.5f,p.getZ()+.5f))
                .sub(center).mul(units,-units,units).add(50,50,0);
    }
    void rotate() { turn=(turn+1)%4; project(); }
    boolean cycle(MachinePanel panel,int by) {
        if (panel.ports().isEmpty()) return false;
        pinned=floorMod((pinned<0?by<0?0:-1:pinned)+by,panel.ports().size());
        return true;
    }
    void resetPin() { pinned=-1; }
    MachinePanel.Port port(MachinePanel p) {
        if (hovering!=null) return hovering;
        for (var port:p.ports()) if (port.at().equals(p.state().at())) return port;
        return p.ports().getFirst();
    }
    void add(Area box, MachinePanel panel,List<Hit> hits,double mx,double my,Consumer<MachinePanel.Port> show,Runnable locate) {
        boolean over=box.has(mx,my);
        hovering=pinned>=0 && pinned<panel.ports().size()?panel.ports().get(pinned):null;
        double best=Double.POSITIVE_INFINITY;
        double scale=min(box.w(),box.h())/100.;
        if (over && hovering==null) for(var port:panel.ports()) {
            var p=point(port.at());
            double dist=hypot(box.cx()+(p.x-50)*scale-mx,box.cy()+(p.y-50)*scale-my);
            if (dist<best) { hovering=port;best=dist; }
        }
        var selected=hovering;
        var name=selected==null?tr("hardware.model"):PortTable.name(selected);
        var hint=selected==null?tr("hardware.modelHelp"):details(panel,selected,tr("hardware.modelHelp"));
        var c=new Cell(box.w(),name,hint,selected==null?locate:()->show.accept(selected),this::rotate,null,CabinetInput.PRINTED);
        hits.add(new Hit(box,c.pointing(selected==null?null:selected.at()),null,-1));
    }

    void draw(CabinetInk ink,Area box,InstrumentMotion motion,MachinePanel panel,@Nullable BlockPos target) {
        ink.die(MODEL,box.x()-2,box.y()-1,box.w()+4,box.h()+3);
        var g=ink.g;
        double scale=min(box.w(),box.h())/100.;
        ink.clip(new Area(box.x()+1,box.y()+1,box.w()-2,box.h()-2));
        ink.push(box.cx()-50*scale,box.cy()-50*scale,scale,scale);
        var p=g.pose();
        p.pushPose();
        p.translate(50,50,120);
        p.scale(units,-units,units);
        p.translate(-center.x,-center.y,-center.z);
        p.mulPose(camera);
        float phase=(float)(InstrumentMotion.crank(panel)?motion.progress():motion.phase()-floor(motion.phase()));
        boolean drawn=body!=null && body.draw(g,phase,motion.moving());
        p.popPose();
        if (!drawn) {
            if (!controller.isEmpty()) ink.item(controller,50,50,70,false,false);
            else {
                ink.push(2,2,3,3);
                fallback.draw(g,0,0,target);
                ink.pop();
            }
        }
        BlockPos pin=target!=null?target:hovering!=null?hovering.at():panel.state().at();
        if (pin==null) pin=panel.ports().stream().filter(port->port.link()==MachinePanel.Link.ITEM_IN)
                .map(MachinePanel.Port::at).findFirst().orElse(null);
        if (pin!=null && (drawn || !controller.isEmpty())) {
            p.pushPose();p.translate(0,0,256);
            highlight(ink,pin,InstrumentMotion.fault(panel) && pin.equals(panel.state().at()));
            p.popPose();
        }
        ink.pop();
        g.disableScissor();
    }

    private void highlight(CabinetInk ink,BlockPos pin,boolean fault) {
        var at=point(pin);
        if (at.x<0 || at.y<0 || at.x>100 || at.y>100) return;
        int bright=fault?0xffff6940:0xffffc040;
        float d=.472f;
        var corners=new Vector3f[8];
        for(int i=0;i<8;i++) {
            var v=new Vector3f((i&1)==0?-d:d,(i&2)==0?-d:d,(i&4)==0?-d:d);
            corners[i]=camera.transform(v).mul(units,-units,units).add(at);
        }
        for(int i=0;i<8;i++) for(int k=1;k<=4;k*=2) {
            if ((i&k)!=0) continue;
            var a=corners[i]; var b=corners[i|k];
            if (a.z+b.z<-units*.53) continue;
            ink.rule(a.x,a.y,b.x,b.y,2.3,0x66452305);
            ink.rule(a.x,a.y,b.x,b.y,.82,bright);
        }
        ink.die(HALO,at.x-10,at.y-10,20,20);
        if (units<10 || fault) ink.die(fault?FAULT:SIGNAL,at.x-4.5,at.y-4.5,9,9);
    }

    /** The world face cannot render itself into its own finder. Use the same projection and hit
     * coordinates as the full model, with one tiny relief square at each part and the chosen port. */
    void diagram(InstrumentCanvas canvas, Area box, MachinePanel panel, BlockPos target) {
        double scale = min(box.w(), box.h()) / 100.;
        canvas.push(box.cx() - 50 * scale, box.cy() - 50 * scale, scale, scale);
        double size = clamp(units * .67, 2.0, 12.0);
        int stride = max(1, ceilDiv(positions.size(), 96));
        for (int i = 0; i < positions.size(); i += stride) {
            var v = point(origin.offset(positions.get(i)));
            if (canvas instanceof WorldInk world) {
                double depth=5.5+clamp(v.z*.064,-2.5,2.5);
                world.slab(v.x-size/2,v.y-size/2,size,size,1.7,depth,world.stock.rim(),world.stock.face());
                world.solid(v.x-size/2,v.y-size/2,size,.76,depth+.1,
                        WorldInk.shade(world.stock.accent(),.87),world.print);
            } else {
                canvas.tile(v.x-size/2,v.y-size/2,size,size,0xff574837);
                canvas.tile(v.x-size/2,v.y-size/2,size,1.2,0xffb19a70);
            }
        }
        if (canvas instanceof WorldInk world) world.plane(8.3);
        for (var port : panel.ports()) {
            var v = point(port.at());
            canvas.tile(v.x - 2, v.y - 2, 4, 4, 0xff7de0c5);
        }
        var focus = point(target);
        canvas.box(focus.x - 6, focus.y - 6, 12, 12, 1.8, 0xffffc657);
        canvas.pop();
    }

    static Component details(MachinePanel panel,MachinePanel.Port port,Component help) {
        int index=port.resourceIndex(panel.ports());
        if (index<0) return help;
        var result=Component.empty();
        int n=0;
        for (var c:panel.signals().contents()) {
            if (c.port()!=index || !c.matches(port.link())) continue;
            if (n++>0) result.append("\n");
            if (n>7) { result.append("…");break; }
            result.append(Integer.toString(c.slot()+1)).append(" · ");
            if (c.empty()) result.append(tr("empty"));
            else switch(c.kind()) {
                case FLUID -> result.append(PanelResource.fluidName(c.fluid()));
                case ITEM -> result.append(c.item().getHoverName());
                case ENERGY -> result.append(c.energy().toString());
            }
            result.append(" · ").append(CabinetInk.number(c.amount()));
            if (c.capacity()>0) result.append("/").append(CabinetInk.number(c.capacity()));
            if (c.kind()!=PanelResource.Kind.ITEM)
                result.append(" ").append(tr(c.kind()==PanelResource.Kind.FLUID?"unit.mb":"unit.fe"));
        }
        return n==0?help:result.append("\n").append(help);
    }
}
