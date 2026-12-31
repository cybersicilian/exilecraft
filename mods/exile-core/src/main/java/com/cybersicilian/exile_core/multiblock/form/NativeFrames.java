package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Offset;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** The working assembly keeps its controller, storage, native assembly checks and
 * original renderer. Only the paid fittings carry a link. No synthetic controller
 * or copy of the original machine is created, including on the first retrofit. */
final class NativeFrames {
    private NativeFrames() {}

    record Work(String action,String slots,List<Integer> feed,List<Integer> receipts,int fluids,String gauge,int divisor,List<Integer> bay) {
        Work {
            bay=List.copyOf(bay);
            if (!bay.isEmpty() && (bay.size()!=5 || bay.stream().anyMatch(n->n< -64 || n>64)
                    || Math.abs(bay.get(3))+Math.abs(bay.get(4))!=1))
                throw new IllegalArgumentException("Invalid native observation point");
            feed=List.copyOf(feed);
            receipts=List.copyOf(receipts);
            if (action==null || !action.matches("[A-Z_]{1,32}") || !List.of("oritech","procesado","positions","none").contains(slots)
                    || fluids< -1 || fluids>16 || gauge==null || divisor<=0 || feed.size()>16 || receipts.size()>16
                    || java.util.stream.Stream.concat(feed.stream(),receipts.stream()).anyMatch(i->i<0 || i>255)
                    || !java.util.Collections.disjoint(feed,receipts))
                throw new IllegalArgumentException("Invalid native presentation");
        }
    }

    record Drawing(String block,String kind,String orientation,int height,InterfacePlan plan,
                   Map<String,List<String>> sides,Work work) {
        Drawing {
            var id=ResourceLocation.parse(block);
            if (work==null || !id.getNamespace().equals(kind) || !(kind.equals("oritech") || kind.equals("celestech"))
                    || !List.of("none","horizontal","up","down").contains(orientation)
                    || height<0 || height>6 || !plan.ports().keySet().equals(sides.keySet())
                    || !List.of(block).equals(plan.choices().get(plan.controller())))
                throw new IllegalArgumentException("Unexpected native frame target "+block);
            var frozen=new HashMap<String,List<String>>();
            sides.forEach((k,v)->frozen.put(k,List.copyOf(v)));
            sides=Map.copyOf(frozen);
        }
    }

    private record Catalog(Map<String,Layout> layouts,Map<BlockPos,List<Layout>> candidates) {}
    private static volatile Catalog catalog=new Catalog(Map.of(),Map.of());

    static void reload(ResourceManager resources) {
        var list=resources.getResource(ResourceLocation.parse("exile_core:exile/native_frames.json"));
        var layouts=new HashMap<String,Layout>();
        var byCell=new HashMap<BlockPos,List<Layout>>();
        if (list.isPresent()) try (var reader=list.get().openAsReader()) {
            var gson=new Gson();
            for (var entry:JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var drawing=gson.fromJson(entry.getValue(),Drawing.class);
                if (!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(drawing.block()))) continue;
                int turns=drawing.orientation().equals("horizontal")?4:1;
                for (int turn=0;turn<turns;turn++) {
                    var layout=layout(entry.getKey(),drawing,turn);
                    if (layouts.put(layout.key(),layout)!=null) throw new IllegalArgumentException(layout.key());
                    for (var offset:layout.sockets()) byCell.computeIfAbsent(offset,k->new ArrayList<>()).add(layout);
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read the native frame designs",e);
        }
        byCell.replaceAll((key,value)->List.copyOf(value));
        catalog=new Catalog(Map.copyOf(layouts),Map.copyOf(byCell));
    }

    private static Layout layout(String name,Drawing drawing,int turn) {
        var plan=drawing.plan();
        var o=plan.origin();
        var frames=new ArrayList<BlockPos>();
        var sockets=new ArrayList<BlockPos>();
        for (int y=0;y<plan.layers().size();y++) {
            var layer=plan.layers().get(y);
            for (int z=0;z<layer.size();z++) for (int x=0;x<layer.get(z).length();x++) {
                var p=new Offset(x-o.x(),y-o.y(),z-o.z()).turn(turn);
                var slot=plan.slot(p,turn);
                if (slot==InterfacePlan.Slot.SOCKET || slot==InterfacePlan.Slot.REQUIRED) {
                    var at=new BlockPos(p.x(),p.y(),p.z());
                    if (at.distManhattan(BlockPos.ZERO)>64) throw new IllegalArgumentException("Native site too large");
                    frames.add(at);
                    if (slot==InterfacePlan.Slot.SOCKET) sockets.add(at);
                }
            }
        }
        if (sockets.isEmpty() || frames.size()>1024) throw new IllegalArgumentException("Invalid native frame count");
        return new Layout(name+"/"+turn,drawing,turn,List.copyOf(frames),List.copyOf(sockets));
    }

    record Layout(String key,Drawing drawing,int turn,List<BlockPos> frames,List<BlockPos> sockets) {
        NativeWindow.Port bay(ServerLevel level,BlockPos root) {
            var p=drawing.work().bay();
            if (p.isEmpty()) return null;
            var raw=new Offset(p.get(0),p.get(1),p.get(2)).turn(turn);
            var delta=new BlockPos(raw.x(),raw.y(),raw.z());
            var gap=root.offset(delta).above();
            if (!frames.contains(delta) || !level.hasChunkAt(gap) || !level.isEmptyBlock(gap)) return null;
            var normal=new Offset(p.get(3),0,p.get(4)).turn(turn);
            return new NativeWindow.Port(delta,Direction.fromDelta(normal.x(),0,normal.z()));
        }

        boolean allows(BlockPos offset,Direction side,Role role) {
            if (side==null || !side.getAxis().isHorizontal() || role!=Role.PANEL && !role.rated()) return false;
            if (!drawing.plan().allows(FramePlans.offset(offset),turn,role.getSerializedName(),side.getStepX(),side.getStepZ()))
                return false;
            if (role==Role.PANEL) return true;
            Direction original=side;
            for (int i=0;i<turn;i++) original=original.getCounterClockWise();
            return drawing.sides().getOrDefault(role.getSerializedName(),List.of()).contains(original.getName());
        }

        boolean owner(BlockEntity be) {
            if (be==null || be.isRemoved()) return false;
            var state=be.getBlockState();
            if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(drawing.block())) return false;
            var dir=state.hasProperty(BlockStateProperties.FACING)?state.getValue(BlockStateProperties.FACING)
                    :state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)?state.getValue(BlockStateProperties.HORIZONTAL_FACING):null;
            if (drawing.orientation().equals("horizontal")) {
                Direction expected=Direction.NORTH;
                for (int i=0;i<turn;i++) expected=expected.getClockWise();
                if (dir!=expected) return false;
            } else if (!(dir==null?"none":dir.getName()).equals(drawing.orientation())) return false;
            return NativeFormation.ready(drawing,be,state);
        }

        boolean fits(ServerLevel world,BlockPos origin) {
            for (var delta:frames) {
                var at=origin.offset(delta);
                if (!world.hasChunkAt(at)) return false;
                var state=world.getBlockState(at);
                if (!(state.getBlock() instanceof MachineFrame frame) || state.getValue(MachineFrame.BOUND)
                        || !drawing.plan().grades().contains(MachineFrame.GRADES[frame.grade])) return false;
                if (MachineFrame.staged(state) && (!(world.getBlockEntity(at) instanceof FormedPartBlockEntity member)
                        || !member.masterPos().equals(origin) || !member.nativeDesign().equals(key))) return false;
            }
            return true;
        }
    }

    record Fit(Layout layout,BlockPos at) {}

    /** Resolve expensive construction candidates only when fitting a new panel.
     * Ambiguous shared spans refuse the action. An installed face has one saved
     * design and owner and never searches for another controller. */
    static Fit prepare(ServerLevel level,BlockPos pos,Direction face,Role role) {
        Fit match=null;
        for (var entry:catalog.candidates().entrySet()) {
            var origin=pos.subtract(entry.getKey());
            if (!level.hasChunkAt(origin)) continue;
            var owner=level.getBlockEntity(origin);
            if (owner==null) continue;
            for (var layout:entry.getValue()) {
                if (!layout.owner(owner) || !layout.allows(entry.getKey(),face,role) || !layout.fits(level,origin)) continue;
                if (match!=null) return null;
                match=new Fit(layout,origin);
            }
        }
        return match;
    }

    static Layout get(String key) { return catalog.layouts().get(key); }
    static Map<String,Layout> layouts() { return catalog.layouts(); }
}
