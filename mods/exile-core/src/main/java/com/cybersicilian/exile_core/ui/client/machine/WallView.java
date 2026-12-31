package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall.Tile;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;

/** Orthographic view of the installed castings. The public windows retain their physical
 * instruments. Only the operator binds switches to the server-authorized screen snapshot. */
final class WallView {
    private final List<Tile> group;
    private final SurfaceMesh mesh=new SurfaceMesh();
    private final PlateMotion[] motions;
    private Plate plate;
    private PanelMeters meters;
    WallLayout layout;

    WallView(List<Tile> group,Plate plate) {
        this.group=List.copyOf(group);
        this.plate=plate;
        motions=new PlateMotion[group.size()];
    }

    static List<Tile> group(List<Tile> all,Tile clicked) {
        // PanelWall returns station order, which always starts at the operating cell.
        return all.stream().filter(t->t.face()==clicked.face() && t.shape().island()==clicked.shape().island()).toList();
    }

    boolean current(FormedMasterBlockEntity master) {
        var all=PanelWall.tiles(master);
        if (!all.contains(group.getFirst()) || !group.equals(group(all,group.getFirst()))) return false;
        plate=MachinePlates.of(master.data()).orElse(null);
        return plate!=null;
    }

    void observe(MachinePanel panel,int width,int height) {
        meters=new PanelMeters(panel);
        layout=WallLayout.fit(group,width,height);
    }

    void draw(GuiGraphics g,CabinetInk ui,InstrumentMotion motion,MachinePanel panel,InstrumentDeck deck,
              ProcessStrip process,List<Hit> hits,long now,FormedMasterBlockEntity master,double tick,
              Runnable more,Runnable close) {
        var pose=g.pose();
        g.flush();
        pose.pushPose();
        Lighting.setupForFlatItems();
        try {
            pose.translate(layout.left(),layout.top(),32);
            pose.scale((float)layout.sx(),(float)layout.sy(),.65f);
            var ink=new WorldInk(ui.font,pose,g.bufferSource(),mesh,motion.book.world().finish(panel.era()),
                    MachinePlate.material(panel.era()),LightTexture.FULL_BRIGHT,true,0,0);
            paint(ink,motion,panel,deck,process,hits,now,master,tick);
            mesh.emit(pose.last(),g.bufferSource());
            // GuiGraphics.flush disables depth while draining its buffers. These are raised castings.
            RenderSystem.enableDepthTest();
            g.bufferSource().endBatch();
        } finally {
            mesh.reset();
            pose.popPose();
            Lighting.setupFor3DItems();
        }
        tools(ui,hits,more,close);
    }

    void tools(CabinetInk ui,List<Hit> hits,Runnable more,Runnable close) {
        ui.push(layout.left(),layout.top(),layout.sx(),layout.sy());
        button(ui,hits,layout.more(),MachinePage.TUNE.mark.rows(),tr("wall.more"),more);
        button(ui,hits,layout.close(),new int[]{17,10,4,10,17},tr("action.close"),close);
        ui.pop();
    }

    void paint(WorldInk ink,InstrumentMotion motion,MachinePanel panel,InstrumentDeck deck,
               ProcessStrip process,List<Hit> hits,long now,FormedMasterBlockEntity master,double tick) {
        ink.viewport(layout);
        ink.mount(motion.book.housing().select(panel.era(),motion.rig.id()));
        ink.style(motion.style);
        ink.energized=InstrumentMotion.running(panel);
        var kind=panel.state().kind();
        int period=master==null?0:PanelReadings.period(master,0);
        long start=master==null?BatchClock.UNKNOWN:BatchClock.started(master.data());
        boolean moving=master==null?motion.moving():master.body().moving(master,(long)tick);
        deck.beginFront();
        for (var seat:layout.seats()) {
            var tile=seat.tile();
            ink.fitted(master==null?null:master.level(),panel.at(),tile);
            ink.push(seat.x(),seat.y(),1,1);
            if (tile.operator()) {
                ConsoleFace.operate(ink,panel,motion,deck.switches,hits,now,null);
            } else {
                int i=tile.index();
                var m=motions[i];
                if (m==null || m.book!=motion.book || m.rig!=motion.rig)
                    motions[i]=m=new PlateMotion(motion.book,motion.rig,plate,tick,i);
                boolean active=m.update(plate,kind,moving,tick,period,start,clip->{});
                if(m.glass.installed()) m.glass.observe(panel,now);
                ConsoleFace.glance(ink,panel.name(),plate,kind,m,active);
                switch (motion.windows.displays().bay(i)) {
                    case GAUGES -> {
                        int n=Math.min(plate.gauges().size(),MachinePlates.MAX_GAUGES);
                        for(int j=0;j<Math.min(n,meters.count());j++) {
                            var box=seat.offset(ConsoleFace.dialBox(n,j));
                            var d=meters.plate(j);
                            var name=d.name().copy().append(" · ").append(d.figure());
                            hits.add(new Hit(box,cell(box,name,motion.notes.gauge(null,panel.gauges().get(j)),null),null,-1));
                        }
                    }
                    case STOCK -> {
                        for(int j=0;j<2;j++) process.wallStock(hits,j==0,seat.offset(ConsoleFace.stockBox(j)));
                    }
                    default -> {}
                }
            }
            ink.pop();
        }
    }

    private static void button(CabinetInk ink,List<Hit> hits,Area a,int[] mask,Component name,Runnable action) {
        ink.die(InstrumentSprite.TAB,a);
        double dx=a.w()/10.,dy=a.h()/10.;
        for(int y=0;y<5;y++) for(int x=0;x<5;x++) if ((mask[y]&(1<<x))!=0)
            ink.tile(a.cx()+(x-2.5)*dx,a.cy()+(y-2.5)*dy,dx+.5,dy+.5,0xff321905);
        hits.add(new Hit(a,cell(a,name,null,action),null,-1));
    }
}
