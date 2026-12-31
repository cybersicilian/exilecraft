package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Observe the loaded game. Retained working cells, the actual material palette and
 * paid panels are read after formation. Never copy expected ports from a plan. */
final class AtlasTransfer {
    private record Stock(String id,List<String> tags) {}
    record Face(int[] offset,int[] face,String role) {}
    private record Sample(String id,int rotation,int variant,List<Stock> palette,List<int[]> cells,
                          List<Face> before,List<Face> after) {}
    private final Map<Block,Integer> indices=new LinkedHashMap<>();
    private final List<int[]> cells=new ArrayList<>();
    private final FormedMasterBlockEntity m;
    private final net.minecraft.world.level.Level level;
    private final BlockPos origin;
    private final net.minecraft.resources.ResourceLocation id;
    private final int rotation;
    private final List<Face> first;
    private List<BlockPos> members;
    private static final Gson JSON=new Gson();

    AtlasTransfer(FormedMasterBlockEntity m) {
        this.m=m;
        this.level=m.level();
        this.id=m.definition();
        this.rotation=m.rotation();
        this.origin=m.getBlockPos();
        var original=MultiblockTable.INSTANCE.get(m.definition()).orElseThrow();
        var chosen=FramePlans.alternative(original,m.spec()).pattern();
        sample(BlockPos.ZERO);
        for (var c:chosen.cells(m.rotation())) sample(new BlockPos(c.dx(),c.dy(),c.dz()));
        first=readFaces();
        if (first.isEmpty()) throw new IllegalStateException("Empty fixture "+m.definition());
        var entry=first.getFirst();
        var normal=Direction.fromDelta(entry.face[0],0,entry.face[1]);
        if (FrameSocket.mount(m,m.getBlockPos(),normal,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)))
            throw new IllegalStateException("Panel mounted on controller");
        var at=m.getBlockPos().offset(entry.offset[0],entry.offset[1],entry.offset[2]);
        if (!(m.level().getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || FrameSocket.mount(m,at,normal,part.rack().item(normal).copy()))
            throw new IllegalStateException("Duplicate at "+at);
    }

    AtlasTransfer(net.minecraft.server.level.ServerLevel world,BlockPos at,NativeFrames.Layout layout) {
        m=null;
        level=world;
        origin=at;
        id=net.minecraft.resources.ResourceLocation.parse(layout.key());
        rotation=layout.turn();
        members=layout.frames();
        sample(BlockPos.ZERO);
        for (var member:members) sample(member);
        first=readFaces();
    }

    AtlasTransfer(SiteFixture site) {
        m=null;
        level=site.level;
        origin=site.controller;
        id=site.id;
        rotation=site.turn;
        var pattern=SiteFrames.variant(id).pattern();
        sample(BlockPos.ZERO);
        for (var c:pattern.cells(rotation)) sample(new BlockPos(c.dx(),c.dy(),c.dz()));
        first=readFaces();
    }

    void checkClearance() {
        var entry=first.getFirst();
        var normal=Direction.fromDelta(entry.face[0],0,entry.face[1]);
        var at=m.getBlockPos().offset(entry.offset[0],entry.offset[1],entry.offset[2]);
        var front=at.relative(normal);
        var previous=m.level().getBlockState(front);
        if (!previous.isAir()) throw new IllegalStateException("Occupied QA aisle "+front);
        try {
            m.level().setBlock(front,Blocks.STONE.defaultBlockState(),FormService.QUIET);
            if (FrameSocket.mount(m,at,normal,FacadeItem.stack(Role.PANEL,PanelGrade.BRASS)))
                throw new IllegalStateException("Accepted blocked panel");
        } finally {
            m.level().setBlock(front,previous,FormService.QUIET);
        }
        if (!readFaces().isEmpty()) throw new IllegalStateException("Residual module after removal");
    }

    private void sample(BlockPos pos) {
        var source=FormedParts.originalState(level,origin.offset(pos)).getBlock();
        int index=indices.computeIfAbsent(source,k->indices.size());
        cells.add(new int[]{pos.getX(),pos.getY(),pos.getZ(),index});
    }

    private List<Face> readFaces() {
        var faces=new ArrayList<Face>();
        var positions=members!=null ? members : m==null ? SiteFrames.variant(id).pattern().cellsOf(SiteFrames.plan(id).frame().charAt(0),rotation)
                .stream().map(c->new BlockPos(c.dx(),c.dy(),c.dz())).toList() : m.frameOffsets();
        for (var pos:positions) {
            var at=origin.offset(pos);
            if (m==null && !MachineFrame.staged(level.getBlockState(at))) continue;
            if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !origin.equals(part.masterPos())) throw new IllegalStateException("Unbound "+at);
            if (!part.fitted()) continue;
            for (var side:part.rack().faces()) {
                var role=part.rack().role(side);
                if (role!=Role.FRAME) faces.add(new Face(new int[]{pos.getX(),pos.getY(),pos.getZ()},
                        new int[]{side.getStepX(),side.getStepZ()},role.getSerializedName()));
            }
        }
        return List.copyOf(faces);
    }

    void finish(int variant) {
        var second=readFaces();
        if (second.isEmpty() || second.equals(first)) throw new IllegalStateException("Identical mounting layout");
        var palette=indices.keySet().stream().map(block->new Stock(BuiltInRegistries.BLOCK.getKey(block).toString(),
                block.builtInRegistryHolder().tags().map(t->t.location().toString()).sorted().toList())).toList();
        var sample=new Sample(id.toString(),rotation,variant,palette,cells,first,second);
        try {
            Files.writeString(Path.of("atlas.jsonl"),JSON.toJson(sample)+"\n",
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
}
