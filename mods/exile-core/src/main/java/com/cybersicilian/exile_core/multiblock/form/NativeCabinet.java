package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A short lived monitor for one actual panel, never a new world registration. The watch
 * is reached at the paid face. Only the external upgrade directory is addressed at the
 * owner. Native controls, the service read action and paid diagnostics stay native. */
public final class NativeCabinet implements MachineHost.Monitor {
    private final WeakReference<FormedPartBlockEntity> panel;
    private final NativeAccess.Target target;
    private final NativeFrames.Layout design;
    private final Direction face;
    private final BlockPos at,root;
    private final long revision;
    private final CompoundTag scratch=new CompoundTag();
    private final Component name;
    private final MachinePanel.Era era;

    private NativeCabinet(NativeAccess link) {
        panel=new WeakReference<>(link.part());
        target=link.target();
        design=link.design();
        at=link.part().getBlockPos().immutable();
        face=link.face();
        revision=link.revision();
        root=link.root();
        name=design.service()?Component.literal(StationPanel.title(design.drawing().block()))
                :link.level().getBlockState(root).getBlock().getName();
        era=switch (link.part().rack().module(face).grade()) {
            case PRIMITIVE -> MachinePanel.Era.HEARTH;
            case BRASS, BRONZE -> MachinePanel.Era.MILL;
            case STEEL -> MachinePanel.Era.FOUNDRY;
            case COBALT, DURATIUM -> MachinePanel.Era.STAR;
        };
    }

    static boolean open(ServerPlayer player,NativeAccess link) {
        var cabinet=new NativeCabinet(link);
        if (!cabinet.valid(player)) return false;
        var hardware=RackGrid.view(player.serverLevel(),link.root());
        if (hardware.direct.isEmpty() && hardware.connectors.isEmpty()) return false;
        MachinePanels.open(player,cabinet);
        return true;
    }

    public boolean valid(ServerPlayer viewer) {
        var level=viewer.serverLevel();
        var part=panel.get();
        if (!viewer.isAlive() || viewer.isSpectator() || part==null || part.isRemoved() || part.getLevel()!=level
                || !level.hasChunkAt(at) || !level.hasChunkAt(root) || level.getBlockEntity(at)!=part
                || !viewer.canInteractWithBlock(at,1) || !level.mayInteract(viewer,at)
                || !FrameSocket.clear(level,at,face) || !ControllerRights.permits(viewer,root,ControllerRights.Action.READ)) return false;
        var link=NativeAccess.link(part,face);
        return target.matches(link) && link.role()==FrameSocket.Role.PANEL && revision==link.revision()
                && (!design.service() || viewer.mayBuild() && ServicePosts.permitted(viewer,root,design));
    }

    public BlockPos root() { return root; }
    @Override public BlockPos controllerPos() { return at; }
    @Override public ServerLevel level() { return (ServerLevel)panel.get().getLevel(); }
    @Override public Component name() { return name; }
    @Override public MachinePanel.Era era() { return era; }
    @Override public List<MachinePanel.Gauge> gauges() { return List.of(); }
    @Override public CompoundTag data() { return scratch; }
    @Override public void changed() {}
    @Override public MachinePanel.State state() {
        String reading=design.service()?null:NativeRoutes.instrument(level(),root,face,design.drawing().block());
        return MachinePanel.State.of(MachinePanel.Kind.IDLE,Component.literal(
                reading==null?"External equipment · Use the panel normally for native operation":reading));
    }
}
