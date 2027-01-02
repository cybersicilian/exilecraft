package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree;
import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels.Act;
import com.cybersicilian.exile_core.multiblock.panel.UpgradePage;
import com.cybersicilian.exile_core.multiblock.panel.UpgradePage.Entry;
import com.cybersicilian.exile_core.multiblock.panel.UpgradePage.Feedback;
import com.cybersicilian.exile_core.net.ToClient;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * A directory belongs to one already authorized panel watch. A displayed index has meaning
 * only while that watch, the physical mount and its revision survive. The directory never
 * holds a chunk, authorizes the native machine or transfers material.
 */
public final class RackDesk {
    private static final AtomicLong SERIAL=new AtomicLong();
    private int page;
    private long ticket;
    private Feedback feedback=Feedback.NONE;
    private UpgradePage published;
    private WeakReference<Object> controller=new WeakReference<>(null);
    private int lastAction=Integer.MIN_VALUE;
    private record Grip(WeakReference<FormedPartBlockEntity> part,long revision,Direction face,FrameTool tool) {
        boolean same(Grip other) {
            return part.get()==other.part.get() && face==other.face && revision==other.revision && tool==other.tool;
        }
        boolean matches(FormedPartBlockEntity now,Direction side,FrameTool stock) {
            return part.get()==now && now!=null && now.fitted() && !now.isRemoved() && face==side
                && tool==stock && now.rack().module(side)==stock && now.rack().revision(side)==revision;
        }
    }
    private List<Grip> grips=List.of();

    private static boolean canWrite(ServerPlayer player,BlockPos root) {
        return player.isAlive() && player.mayBuild() && !player.isSpectator()
            && ControllerRights.permits(player,root,ControllerRights.Action.FIT);
    }

    private static FormedPartBlockEntity member(ServerLevel level,BlockPos root,RackTree.Row<FrameTool> row) {
        if (row==null) return null;
        BlockPos at=RackGrid.pos(row.face().at());
        Direction side=RackGrid.side(row.face());
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || part.isRemoved() || !part.fitted() || part.rack().module(side)!=row.tool().value()) return null;
        if (part.rack().annex()) {
            // View.find/row comes only from a live, uncontested circuit of this exact root.
            return root.equals(part.rack().binding()) ? part : null;
        }
        return root.equals(part.masterPos()) && RackFit.attached(level,part,side) ? part : null;
    }

    /** Reserve one directory operation before validating any potentially large assembly. */
    public boolean begin(int tick) {
        if (lastAction==tick) return false;
        lastAction=tick;
        return true;
    }

    /** The watch has already checked the current dimension, owner, reach and access policy. */
    public void request(ServerPlayer player,Act msg,BlockPos root,boolean writable) {
        var level=player.serverLevel();
        feedback=Feedback.STALE;
        if (published==null || !published.available() || !published.host().equals(msg.at())
                || !level.hasChunkAt(root) || controller.get()==null
                || controller.get()!=identity(level,root,msg.at())) return;
        if (msg.action().equals(UpgradePage.PAGE)) {
            if (!msg.arg().equals(Long.toString(ticket)) || published.ticket()!=ticket || msg.value()<0) return;
            page=Math.min(UpgradePage.last(published.total()),msg.value());
            ticket=SERIAL.incrementAndGet();
            feedback=Feedback.NONE;
            return;
        }
        if (!writable || !canWrite(player,root) || !ControllerRights.permits(player,root,ControllerRights.Action.READ)) {
            feedback=Feedback.DENIED;
            return;
        }
        if (published.ticket()!=ticket) return;
        int slot=slot(msg.arg(),ticket,grips.size());
        if (slot<0 || !published.entries().get(slot).adjustable()) return;
        var view=RackGrid.view(level,root);
        var row=view.row(page*UpgradePage.LIMIT+slot);
        var part=member(level,root,row);
        if (part==null) return;
        var grip=grips.get(slot);
        var side=RackGrid.side(row.face());
        if (!grip.matches(part,side,row.tool().value())) return;
        if (!level.mayInteract(player,part.getBlockPos()) || !level.shouldTickBlocksAt(part.getBlockPos())) {
            feedback=Feedback.DENIED;
            return;
        }
        var rack=part.rack();
        boolean enabled=rack.enabled(side);
        int priority=rack.priority(side);
        if (msg.action().equals(UpgradePage.ENABLE) && msg.value()>=0 && msg.value()<=1)
            enabled=msg.value()!=0;
        else if (msg.action().equals(UpgradePage.PRIORITY) && msg.value()>=0 && msg.value()<=3)
            priority=msg.value();
        else return;
        if (rack.adjust(side,grip.revision,enabled,priority,rack.channel(side))) {
            ticket=SERIAL.incrementAndGet();
            feedback=Feedback.NONE;
            var pos=part.getBlockPos();
            var state=part.getBlockState();
            level.sendBlockUpdated(pos,state,state,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    static int slot(String address,long ticket,int count) {
        String prefix=ticket+"/";
        if (!address.startsWith(prefix) || address.length()!=prefix.length()+1) return -1;
        int index=address.charAt(prefix.length())-'0';
        return index>=0 && index<count && index<UpgradePage.LIMIT ? index : -1;
    }

    private static Object identity(ServerLevel level,BlockPos root,BlockPos at) {
        if (!level.hasChunkAt(root) || !level.hasChunkAt(at)) return null;
        var main=level.getBlockEntity(root);
        return main!=null || root.equals(at) ? main : level.getBlockEntity(at);
    }

    /** Refresh even when the main cabinet bands did not change. Keep the read budget to
     * the installed local faces and a single fixed-size range of the remote directory. */
    public void send(ServerPlayer viewer,BlockPos at,BlockPos host,boolean writable,boolean open) {
        var level=viewer.serverLevel();
        Object owner=identity(level,host,at);
        boolean read=owner!=null && ControllerRights.permits(viewer,host,ControllerRights.Action.READ);
        var view=read?RackGrid.view(level,host):new RackGrid.View();
        int count=view.size();
        boolean available=read && (count>0 || !view.connectors.isEmpty());
        if (!available && published==null) return;
        boolean write=available && writable && canWrite(viewer,host);
        long now=level.getGameTime();
        var issue=view.problem();
        var current=new ArrayList<Grip>(UpgradePage.LIMIT);
        var rows=new ArrayList<Entry>(UpgradePage.LIMIT);
        page=Math.min(page,UpgradePage.last(count));
        boolean stale=published==null || published.ticket()!=ticket || published.page()!=page || published.available()!=available || controller.get()!=owner;
        int offset=page*UpgradePage.LIMIT;
        for (int slot=0;slot<UpgradePage.LIMIT && slot<count-offset;slot++) {
            var row=view.row(offset+slot);
            var face=row.face();
            var stock=row.tool().value();
            var pos=RackGrid.pos(face.at());
            var side=RackGrid.side(face);
            var part=member(level,host,row);
            var grip=new Grip(new WeakReference<>(part),part==null?-1:part.rack().revision(side),side,stock);
            current.add(grip);
            if (slot>=grips.size() || !grips.get(slot).same(grip)) stale=true;
            boolean loaded=part!=null && level.shouldTickBlocksAt(pos);
            boolean adjust=write && loaded && level.mayInteract(viewer,pos);
            var fault=row.fault();
            if (fault==Fault.NONE) fault=!loaded ? Fault.UNLOADED : RackFit.check(level,host,pos,side,stock);
            var meter=part==null?null:RackGrid.meter(level,face);
            double watts=meter==null?-1:meter.watts(now);
            var state=meter==null?Status.WAITING:meter.status(now);
            boolean working=meter!=null && fault==Fault.NONE && meter.working(now);
            String name=stock.spec.name();
            if (fault==Fault.NONE && (stock.spec.bay() || stock.spec.yard())) {
                int sections=RackFit.sections(level,host,pos,side,stock);
                name+=" · "+sections+(sections==1?" section":" sections");
                if (stock.spec.bay()) state=Status.READY;
            }
            rows.add(new Entry(pos,side,name,stock.grade().ordinal(),row.distance(),
                    watts,fault,state,working,row.tool().enabled(),row.tool().priority(),adjust));
        }
        if (open || stale || current.size()!=grips.size()) ticket=SERIAL.incrementAndGet();
        UpgradePage next=new UpgradePage(at,ticket,page,count,view.capacity(),view.used(),view.direct.size(),
                available,!host.equals(at),rows,issue==null?Fault.NONE:issue.fault(),
                issue==null?host:RackGrid.pos(issue.at()),feedback);
        if (!open && next.equals(published)) return;
        if (ToClient.send(viewer,next)) {
            controller=new WeakReference<>(owner);
            grips=List.copyOf(current);
            published=next;
            feedback=Feedback.NONE;
        }
    }
}
