package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A fitted cabinet grants access through exactly one face. Holding its screen open
 * does not reserve a chunk, a survey or a right to operate its replacement. */
public final class PanelGrip {
    private final WeakReference<FormedPartBlockEntity> fitting;
    private final WeakReference<BlockEntity> controller;
    private final BlockPos at;
    private final Direction face;
    private final FrameSocket.Role role;
    private final long revision, survey;

    private PanelGrip(FormedPartBlockEntity part, Direction face, BlockEntity owner, long survey) {
        fitting=new WeakReference<>(part);
        controller=new WeakReference<>(owner);
        at=part.getBlockPos().immutable();
        this.face=face;
        role=part.rack().role(face);
        revision=part.rack().revision(face);
        this.survey=survey;
    }

    public static PanelGrip at(ServerPlayer viewer,BlockPos root,BlockPos at,Direction face) {
        var level=viewer.serverLevel();
        if (face==null || !level.hasChunkAt(root) || !level.hasChunkAt(at)
                || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()) return null;
        var owner=level.getBlockEntity(root);
        long revision=0;
        if (!(owner instanceof FormedMasterBlockEntity)) {
            var site=SiteFrames.resolve(level,at,face,part.rack().role(face));
            if (site==null || site.owner()!=owner) return null;
            revision=site.revision();
        }
        var grip=new PanelGrip(part,face,owner,revision);
        return grip.valid(viewer,root)?grip:null;
    }

    public boolean valid(ServerPlayer viewer,BlockPos root) {
        var level=viewer.serverLevel();
        var part=fitting.get();
        var owner=controller.get();
        if (!viewer.isAlive() || viewer.isSpectator() || part==null || owner==null
                || owner.isRemoved() || part.isRemoved() || part.getLevel()!=level || owner.getLevel()!=level
                || !level.hasChunkAt(at) || !level.hasChunkAt(root)
                || level.getBlockEntity(at)!=part || level.getBlockEntity(root)!=owner
                || !part.fitted() || !root.equals(part.masterPos())
                || part.rack().role(face)!=role || revision!=part.rack().revision(face)
                || !level.mayInteract(viewer,root) || !level.mayInteract(viewer,at)
                || viewer.distanceToSqr(at.getCenter())>MachinePanels.REACH*MachinePanels.REACH) return false;
        if (owner instanceof FormedMasterBlockEntity master)
            return role==FrameSocket.Role.PANEL && !master.unforming()
                    && FrameSocket.allows(master,at,role,face) && FrameSocket.clear(level,at,face);
        if (role!=FrameSocket.Role.PANEL && role!=FrameSocket.Role.SIGNAL) return false;
        var site=SiteFrames.resolve(level,at,face,role);
        return site!=null && site.owner()==owner && site.revision()==survey
                && (role==FrameSocket.Role.SIGNAL || FrameSocket.clear(level,at,face));
    }
}
