package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.DisplayKeys;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels.Act;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import com.cybersicilian.exile_core.multiblock.panel.PlateSight;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One transient label under the crosshair for a cabinet without its own operator
 * footer. The renderer supplies a physical part. The viewer supplies the name. */
final class InstrumentFocus {
    private InstrumentFocus() {}
    private static final Focus focus=new Focus();
    private static int wait;
    private static long seen;
    private static InstrumentTag.Label visible;
    static final long DWELL=260;

    record Target(UUID viewer,BlockPos pos,Direction side,String plan,String part) {}
    static final class Focus {
        Target current;
        long since;
        boolean spoken;
        void offer(Target target,long now) {
            if(target==null || !target.equals(current) || now<since) {
                current=target;
                since=now;
                spoken=false;
            }
        }
        boolean ready(long now) { return current!=null && now-since>=DWELL; }
    }

    private static BlockHitResult hit(Minecraft mc) {
        if(mc.level==null || mc.player==null || mc.screen!=null || mc.options.hideGui
                || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity()!=mc.player
                || !mc.player.isAlive() || !(mc.hitResult instanceof BlockHitResult block)
                || block.getType()!=HitResult.Type.BLOCK) return null;
        return block;
    }
    private static DisplayKeys.Point point(BlockPos pos,Direction side,double z) {
        var mc=Minecraft.getInstance();
        var block=hit(mc);
        if(block==null || block.getDirection()!=side || !block.getBlockPos().equals(pos)) return null;
        var center=Vec3.atCenterOf(pos);
        return DisplayKeys.Point.project(side,mc.gameRenderer.getMainCamera().getPosition().subtract(center),
                block.getLocation().subtract(center),z);
    }

    static void receiver(BlockPos pos,Direction side,DisplayMotion d) {
        var p=point(pos,side,DisplayKeys.SURFACE);
        if(p!=null) offer(pos,side,d.book,d.rig.id(),d.plate.era(),InstrumentTag.receiver(d,p));
    }
    static void passive(BlockPos pos,Direction side,Plate plate,PlateMotion m) {
        var shell=m.book.housing().select(plate.era(),m.rig.id());
        var p=point(pos,side,MachinePlate.OUT+shell.pick());
        if(p!=null)offer(pos,side,m.book,m.rig.id(),plate.era(),InstrumentTag.passive(plate,m,p));
    }

    private static void offer(BlockPos pos,Direction side,InstrumentBook book,String rig,Era era,InstrumentTag tag) {
        if(tag==null) { clear();return; }
        var id=Minecraft.getInstance().player.getUUID();
        long now=Util.getMillis();
        if(now-seen>300) clear();
        seen=now;
        focus.offer(new Target(id,pos.immutable(),side,rig,tag.id()),now);
        visible=tag.read(book.studies(),era,rig,PanelKnowledge.viewer(id));
    }
    static void clear() {
        focus.offer(null,0);
        visible=null;
        wait=0;
    }
    private static boolean looking(Minecraft mc) {
        var t=focus.current;
        if(t==null)return false;
        var block=hit(mc);
        return block!=null && block.getBlockPos().equals(t.pos()) && block.getDirection()==t.side()
                && t.viewer().equals(mc.player.getUUID()) && Util.getMillis()-seen<300;
    }

    static void tick(Minecraft mc) {
        if(!looking(mc)) { clear();return; }
        // Ask for one's own sheet even when the novice sees no label. No source
        // position, foreign player id or component name is sent in this request.
        if(wait>0) { wait--;return; }
        if(mc.getConnection()==null || !mc.getConnection().hasChannel(PlateSight.Request.TYPE)
                || mc.player.isShiftKeyDown() || mc.player.isSpectator()) return;
        wait=19;
        var read=new Act(focus.current.pos(),PlateSight.LOOK,PlateSight.INSPECT,0);
        PacketDistributor.sendToServer(new PlateSight.Request(-1,read));
    }

    static void render(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(visible==null || !focus.ready(Util.getMillis()) || !looking(mc))return;
        var g=e.getGuiGraphics();
        if(visible.name()!=null) draw(g,mc.font,g.guiWidth(),g.guiHeight(),visible);
        if(!focus.spoken && mc.options.narrator().get().shouldNarrateSystem()) {
            focus.spoken=true;
            mc.getNarrator().sayNow(visible.narration());
        }
    }

    /** The small top plate is clear of the pointer, action bar and instrument digits.
     * Reserve the full width of text under custom GUI scales and translations. */
    static void draw(GuiGraphics g,net.minecraft.client.gui.Font font,int width,int height,InstrumentTag.Label label) {
        int wrap=Math.max(36,Math.min(264,width-38));
        var title=font.split(label.name(),wrap);
        var info=label.line()==null?java.util.List.<net.minecraft.util.FormattedCharSequence>of():font.split(label.line(),wrap);
        int h=(title.size()+info.size())*font.lineHeight+9, w=0;
        for(var line:title) w=Math.max(w,font.width(line));
        for(var line:info) w=Math.max(w,font.width(line));
        int x=(width-w)/2, y=Math.max(5,Math.min(height/2-h-18,height/10-h/2));
        int brass=label.warning()?0xffed854c:0xffbd8f49;
        int edge=label.warning()?0xff81261e:0xff765639;
        int light=label.warning()?0xffffb789:0xffffdc8e;
        // Chamfered keeper, inner lip, screw pins and a short pointing tab.
        g.fill(x-12,y+2,x+w+12,y+h,0xd20e0907);
        g.fill(x-10,y,x+w+10,y+h+2,0xd20e0907);
        g.fill(x-11,y+2,x+w+11,y+h-1,edge);
        g.fill(x-9,y+1,x+w+9,y+h,brass);
        g.fill(x-9,y+1,x+w+9,y+2,light);
        g.fill(x-10,y+3,x+w+10,y+h-2,0xff312625);
        g.fill(x-8,y+2,x+w+8,y+h-1,0xff211c1c);
        for(int side:new int[]{x-7,x+w+6}) {
            g.fill(side-1,y+h/2-1,side+2,y+h/2+2,edge);
            g.fill(side-1,y+h/2-1,side+1,y+h/2+1,brass);
            g.fill(side-1,y+h/2-1,side,y+h/2,light);
        }
        for(int i=0;i<4;i++)g.fill(width/2-3+i,y+h+i,width/2+4-i,y+h+i+1,i>1?edge:brass);
        int row=y+5;
        for(var line:title) {
            g.drawString(font,line,(width-font.width(line))/2,row,label.warning()?0xffffbc89:0xffffe5aa,false);
            row+=font.lineHeight;
        }
        for(var line:info) {
            g.drawString(font,line,(width-font.width(line))/2,row,0xffede2cd,false);
            row+=font.lineHeight;
        }
    }
}
