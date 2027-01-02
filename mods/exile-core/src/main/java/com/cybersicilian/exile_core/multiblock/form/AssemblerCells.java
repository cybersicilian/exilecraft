package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Address;
import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/**
 * A pair of complete independently powered native cells, never two executions
 * of a recipe on one controller. The extra five addresses pass through both
 * paid hatches, their policies and their remaining throughput. A partner is
 * resolved anew for every call. A chain can never recursively delegate.
 */
record AssemblerCells(NativeAccess access, IItemHandler local) implements IItemHandler {
    static final String ID="oritech:assembler_block";
    static final String ARM="auxiliary_chamber";
    static final int SLOTS=5;

    static boolean accepts(String family,FrameTool tool) {
        return ID.equals(family) && ARM.equals(tool.series);
    }

    private static boolean eligible(NativeAccess link) {
        return link!=null && ID.equals(link.design().drawing().block())
                && (link.role()==Role.INPUT || link.role()==Role.OUTPUT);
    }
    static boolean sharing(NativeAccess link) {
        return eligible(link) && link.part().rack().pair(link.face())!=null;
    }

    static boolean toggle(ServerPlayer actor,NativeAccess link) {
        if (!eligible(link) || !actor.isShiftKeyDown() || !actor.mayBuild() || !link.open()) return false;
        var rack=link.part().rack();
        if (rack.pair(link.face())!=null) {
            rack.pair(link.face(),null);
            actor.displayClientMessage(Component.literal("○ Independent cell"),true);
            return true;
        }
        var peer=neighbor(link.level(),link.root());
        if (peer==null || !link.level().mayInteract(actor,peer)) {
            actor.displayClientMessage(Component.literal("× Face two Auxiliary Chambers across one empty block, one per Assembler"),true);
            return true;
        }
        rack.pair(link.face(),new Consent(actor.getUUID(),peer));
        var current=NativeAccess.link(link.part(),link.face());
        actor.displayClientMessage(Component.literal(current!=null && partner(current)!=null
                ?"✓ Paired work cells · two independent drives":"◇ Arm the matching hatch on the other cell"),true);
        return true;
    }

    record Consent(UUID builder, BlockPos root) {}
    private static Address arm(ServerLevel level,BlockPos root) {
        var view=RackGrid.view(level,root);
        for (int p=3;p>=0;p--) {
            // Keep the view's established ordering, but look past other workers.
            for (int i=0;;i++) {
                Row<FrameTool> row=view.worker(p,i);
                if (row==null) break;
                if (!ARM.equals(row.tool().value().series)) continue;
                var at=RackGrid.pos(row.face().at());
                if (level.hasChunkAt(at) && level.shouldTickBlocksAt(at)
                        && level.getBlockEntity(at) instanceof FormedPartBlockEntity part
                        && RackGrid.attached(level,root,part,row)
                        && FrameSocket.clear(level,at,RackGrid.side(row.face()))) return row.face();
            }
        }
        return null;
    }

    private static BlockPos neighbor(ServerLevel level,BlockPos root) {
        var head=arm(level,root);
        if (head==null) return null;
        var side=RackGrid.side(head);
        if (!side.getAxis().isHorizontal()) return null;
        var other=RackGrid.pos(head.at()).relative(side,2);
        if (!level.hasChunkAt(other) || !(level.getBlockEntity(other) instanceof FormedPartBlockEntity mount)) return null;
        var opposite=mount.rack().annex()?mount.rack().binding():mount.masterPos();
        if (opposite==null || root.equals(opposite) || !level.hasChunkAt(opposite)
                || !level.shouldTickBlocksAt(opposite)
                || !net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getKey(level.getBlockState(opposite).getBlock()).toString().equals(ID)) return null;
        return RackGrid.address(other,side.getOpposite()).equals(arm(level,opposite))?opposite:null;
    }

    static NativeAccess partner(NativeAccess a) {
        if (!sharing(a) || !a.open()) return null;
        var first=a.part().rack().pair(a.face());
        var other=neighbor(a.level(),a.root());
        if (other==null || !first.root().equals(other)) return null;
        // This is the second controller's own fitted assembly, including its
        // real rotation and occupied sockets. Never redirect a child through a third.
        var station=NativeWork.stationMembers(a.level(),other);
        for (var at:station) {
            if (!a.level().hasChunkAt(at)
                    || !(a.level().getBlockEntity(at) instanceof FormedPartBlockEntity p)
                    || !other.equals(p.masterPos()) || p.rack().annex()) continue;
            for (var side:Direction.Plane.HORIZONTAL) {
                var second=p.rack().pair(side);
                if (second==null || p.rack().role(side)!=a.role() || !second.root().equals(a.root())
                        || !second.builder().equals(first.builder())) continue;
                var b=NativeAccess.link(p,side);
                if (eligible(b) && other.equals(b.root())) return b;
            }
        }
        return null;
    }

    private IItemHandler handler(int index) {
        if (index<0 || index>=2*SLOTS || local.getSlots()!=SLOTS) return null;
        if (index<SLOTS) return local;
        var remote=partner(access);
        if (remote==null) return null;
        var items=NativeAccess.itemPort(remote,false);
        return items.getSlots()==SLOTS?items:null;
    }
    @Override public int getSlots() { return local.getSlots()==SLOTS?2*SLOTS:0; }
    @Override public int getSlotLimit(int index) {
        var port=handler(index);
        return port==null?0:port.getSlotLimit(index%SLOTS);
    }
    @Override public ItemStack getStackInSlot(int index) {
        var port=handler(index);
        return port==null?ItemStack.EMPTY:port.getStackInSlot(index%SLOTS).copy();
    }
    @Override public boolean isItemValid(int index,ItemStack item) {
        var port=handler(index);
        return port!=null && port.isItemValid(index%SLOTS,item);
    }
    private void handoff() {
        var peer=partner(access);
        if (peer==null) return;
        // A real transfer across the bilateral link moves both feed arms. The
        // two native controllers keep their own power draw and recipe progress.
        for (var link:java.util.List.of(access,peer)) {
            var head=arm(link.level(),link.root());
            if (head==null) continue;
            var row=RackGrid.view(link.level(),link.root()).find(head);
            if (row!=null && row.online()) RackGrid.paid(link.level(),row,Double.NaN);
        }
    }
    @Override public ItemStack insertItem(int index,ItemStack item,boolean simulate) {
        var port=handler(index);
        if (port==null) return item;
        int before=item.getCount();
        var left=port.insertItem(index%SLOTS,item,simulate);
        if (!simulate && index>=SLOTS && left.getCount()<before) handoff();
        return left;
    }
    @Override public ItemStack extractItem(int index,int count,boolean simulate) {
        var port=handler(index);
        if (port==null) return ItemStack.EMPTY;
        var taken=port.extractItem(index%SLOTS,count,simulate);
        if (!simulate && index>=SLOTS && !taken.isEmpty()) handoff();
        return taken;
    }
}
