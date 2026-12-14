package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.Pools;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.SequencedPriorityIterator;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Resolve connected pools against the world's actual registry. Expansion is
 * deferred until biome acceptance. No block placement, voxel CSG or alternative
 * save format here. Elements keep their original processors and data markers. */
public record ConnectedPlan(Holder<StructureTemplatePool> root, Optional<ResourceLocation> name, int depth,
        HeightProvider height, Optional<Heightmap.Types> projection, boolean expand, int radius,
        List<PoolAliasBinding> bindings, DimensionPadding padding, LiquidSettings liquid) {

    public Optional<GenerationStub> start(GenerationContext ctx) {
        int y=height.sample(ctx.random(),new WorldGenerationContext(ctx.chunkGenerator(),ctx.heightAccessor()));
        var anchor=new BlockPos(ctx.chunkPos().getMinBlockX(),y,ctx.chunkPos().getMinBlockZ());
        return startAt(ctx,anchor,Optional.empty(),List.of(),false);
    }

    /** Satellite starts can have an exact attachment point and occupied space
     * inherited from their parent. All draws still use the child start's RNG. */
    Optional<GenerationStub> startAt(GenerationContext ctx, BlockPos anchor, Optional<Rotation> fixed,
                                     List<BoundingBox> occupied,boolean averageLand) {
        int y=anchor.getY();
        var aliases=PoolAliasLookup.create(bindings,anchor,ctx.seed());
        var pools=ctx.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        var manager=ctx.structureTemplateManager();
        var rotation=fixed.orElseGet(()->Rotation.getRandom(ctx.random()));
        var pool=root.unwrapKey().flatMap(k->pools.getOptional(aliases.lookup(k))).orElse(root.value());
        var element=pool.getRandomTemplate(ctx.random());
        if (element==EmptyPoolElement.INSTANCE) return Optional.empty();

        BlockPos offset=BlockPos.ZERO;
        if (name.isPresent()) {
            var match=element.getShuffledJigsawBlocks(manager,anchor,rotation,ctx.random()).stream()
                    .filter(b->b.nbt()!=null && name.get().equals(ResourceLocation.tryParse(b.nbt().getString("name"))))
                    .findFirst();
            if (match.isEmpty()) return Optional.empty();
            offset=match.get().pos().subtract(anchor);
        }
        var base=anchor.subtract(offset);
        var bounds=element.getBoundingBox(manager,base,rotation);
        var piece=new PoolElementStructurePiece(manager,element,base,element.getGroundLevelDelta(),rotation,bounds,liquid);
        int x=(bounds.minX()+bounds.maxX())/2, z=(bounds.minZ()+bounds.maxZ())/2;
        int floor=base.getY();
        if (projection.isPresent()) {
            var map=projection.get();
            int ground=PieceFactory.surface(ctx,x,z,map);
            if (averageLand) {
                long sum=ground;
                for (int u : new int[]{bounds.minX(),bounds.maxX()})
                    for (int v : new int[]{bounds.minZ(),bounds.maxZ()})
                        sum+=PieceFactory.surface(ctx,u,v,map);
                ground=(int)Math.round(sum/5.0);
            }
            floor=y+ground;
        }
        piece.move(0,floor-bounds.minY()-piece.getGroundLevelDelta(),0);
        for (var other : occupied) if (other.intersects(piece.getBoundingBox())) return Optional.empty();
        var center=new BlockPos(x,floor+offset.getY(),z);
        return Optional.of(new GenerationStub(center,builder->{
            // 1.21.1 adds even the root to the builder only for positive depth.
            if (depth<=0) return;
            var level=ctx.heightAccessor();
            int low=Math.max(center.getY()-radius,level.getMinBuildHeight()+padding.bottom());
            int high=Math.min(center.getY()+radius,level.getMaxBuildHeight()-padding.top()-1);
            var space=new PieceSpace(new PieceSpace.Box(x-radius,low,z-radius,x+radius,high,z+radius));
            space.exclude(box(piece.getBoundingBox()));
            for (var other : occupied) space.exclude(box(other));
            builder.addPiece(piece);
            var graph=new Graph(ctx,pools,aliases,builder);
            graph.visit(new Node(piece,space,0));
            while (graph.queue.hasNext()) graph.visit(graph.queue.next());
        }));
    }

    private static PieceSpace.Box box(BoundingBox b) {
        return new PieceSpace.Box(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ());
    }

    private record Node(PoolElementStructurePiece piece, PieceSpace space, int level) {}

    private final class Graph {
        final GenerationContext ctx;
        final Registry<StructureTemplatePool> pools;
        final PoolAliasLookup aliases;
        final StructurePiecesBuilder builder;
        final SequencedPriorityIterator<Node> queue=new SequencedPriorityIterator<>();

        Graph(GenerationContext ctx, Registry<StructureTemplatePool> pools, PoolAliasLookup aliases,
              StructurePiecesBuilder builder) {
            this.ctx=ctx;
            this.pools=pools;
            this.aliases=aliases;
            this.builder=builder;
        }

        private Holder<StructureTemplatePool> pool(StructureBlockInfo port) {
            if (port.nbt()==null) return null;
            return pools.getHolder(aliases.lookup(Pools.parseKey(port.nbt().getString("pool")))).orElse(null);
        }

        private boolean usable(Holder<StructureTemplatePool> pool) {
            return pool!=null && (pool.value().size()>0 || pool.is(Pools.EMPTY));
        }

        private BlockPos target(StructureBlockInfo port) {
            return port.pos().relative(JigsawBlock.getFrontFacing(port.state()));
        }

        void visit(Node node) {
            var parent=node.piece;
            var bounds=parent.getBoundingBox();
            PieceSpace interior=null;
            for (var port : parent.getElement().getShuffledJigsawBlocks(ctx.structureTemplateManager(),
                    parent.getPosition(),parent.getRotation(),ctx.random())) {
                var source=pool(port);
                if (!usable(source) || !usable(source.value().getFallback())) continue;
                var available=node.space;
                if (bounds.isInside(target(port))) {
                    if (interior==null) interior=new PieceSpace(box(bounds));
                    available=interior;
                }
                // Both shuffles precede rotation draws, including when the first choice fits.
                var candidates=new ArrayList<StructurePoolElement>();
                if (node.level<depth) candidates.addAll(source.value().getShuffledTemplates(ctx.random()));
                candidates.addAll(source.value().getFallback().value().getShuffledTemplates(ctx.random()));
                attach(node,port,available,candidates);
            }
        }

        private int clearance(BoundingBox bounds, List<StructureBlockInfo> ports) {
            if (!expand || bounds.getYSpan()>16) return 0;
            int extra=0;
            for (var port : ports) {
                if (!bounds.isInside(target(port))) continue;
                var child=pool(port);
                if (child==null) continue;
                extra=Math.max(extra,child.value().getMaxSize(ctx.structureTemplateManager()));
                extra=Math.max(extra,child.value().getFallback().value().getMaxSize(ctx.structureTemplateManager()));
            }
            return extra;
        }

        private void attach(Node node, StructureBlockInfo port, PieceSpace space, List<StructurePoolElement> candidates) {
            var manager=ctx.structureTemplateManager();
            var parent=node.piece;
            var alignment=parent.getElement().getProjection();
            boolean rigid=alignment==Projection.RIGID;
            var from=port.pos();
            var to=target(port);
            int bottom=parent.getBoundingBox().minY();
            int rise=from.getY()-bottom;
            Integer ground=null;
            for (var element : candidates) {
                if (element==EmptyPoolElement.INSTANCE) return;
                for (var rotation : Rotation.getShuffled(ctx.random())) {
                    var ports=element.getShuffledJigsawBlocks(manager,BlockPos.ZERO,rotation,ctx.random());
                    int extra=clearance(element.getBoundingBox(manager,BlockPos.ZERO,rotation),ports);
                    for (var plug : ports) {
                        if (!JigsawBlock.canAttach(port,plug)) continue;
                        var base=to.subtract(plug.pos());
                        var raw=element.getBoundingBox(manager,base,rotation);
                        var childAlignment=element.getProjection();
                        boolean fixed=childAlignment==Projection.RIGID;
                        int plugY=plug.pos().getY();
                        int delta=rise-plugY+to.getY()-from.getY();
                        if (!(rigid && fixed) && ground==null)
                            ground=ctx.chunkGenerator().getFirstFreeHeight(from.getX(),from.getZ(),
                                    Heightmap.Types.WORLD_SURFACE_WG,ctx.heightAccessor(),ctx.randomState());
                        int floor=rigid && fixed ? bottom+delta : ground-plugY;
                        int shift=floor-raw.minY();
                        var bounds=raw.moved(0,shift,0);
                        if (extra>0) bounds.encapsulate(new BlockPos(bounds.minX(),floor+extra+1,bounds.minZ()));
                        if (!space.reserve(box(bounds))) continue;

                        int parentGround=parent.getGroundLevelDelta();
                        int childGround=fixed ? parentGround-delta : element.getGroundLevelDelta();
                        var child=new PoolElementStructurePiece(manager,element,base.above(shift),childGround,rotation,bounds,liquid);
                        int joint=rigid ? from.getY() : fixed ? floor+plugY : ground+delta/2;
                        parent.addJunction(new JigsawJunction(to.getX(),joint-rise+parentGround,to.getZ(),delta,childAlignment));
                        child.addJunction(new JigsawJunction(from.getX(),joint-plugY+childGround,from.getZ(),-delta,alignment));
                        builder.addPiece(child);
                        if (node.level<depth) queue.add(new Node(child,space,node.level+1),port.nbt().getInt("placement_priority"));
                        return;
                    }
                }
            }
        }
    }
}
