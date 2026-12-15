package com.cybersicilian.exile_wilderness.world.wayworks;

import static com.cybersicilian.exile_wilderness.world.wayworks.PieceFactory.*;
import com.cybersicilian.exile_wilderness.mixin.SingleTemplateAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;

/** Query Goety's parent door metadata. The parent is resolved through the
 * registered structure so prediction and ordinary generation use one plan. */
record WingDoors(BlockPos anchor,Rotation rotation,List<BoundingBox> occupied) {
    private static final String ROOT="com.Vivideru.Goety.common.world.structures.";

    /** Apply door markers only after the complete, collision-checked graph is available.
     * A corridor without the required chamber is not a playable boss or vault wing. */
    static GenerationStub finish(CustomLayouts.Profile p,GenerationContext ctx,GenerationStub first,
                                 Supplier<Optional<GenerationStub>> retry) {
        boolean wing=p.route().equals("wing");
        boolean crypt=p.data().has(wing ? "level" : "surface_offset");
        String terminal=p.string("terminal","");
        return new GenerationStub(first.position(),out->{
            var manager=ctx.structureTemplateManager();
            var pools=ctx.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
            int attempts=terminal.isEmpty() ? 1 : 48;
            for (int i=0;i<attempts;i++) {
                var graph=i==0 ? Optional.of(first) : retry.get();
                if (graph.isEmpty()) continue;
                var pieces=new ArrayList<>(graph.get().getPiecesBuilder().build().pieces());
                if (pieces.isEmpty()) continue;
                if (!terminal.isEmpty() && pieces.stream().noneMatch(piece->matches(piece,terminal))) continue;
                if (crypt) {
                    if (!wing) {
                        int lift=(int)call(type(ROOT+"crypt.CryptStructure"),"doorLift",ctx,pieces);
                        if (lift!=0) for (var piece : pieces) piece.move(0,lift,0);
                    }
                    var exits=type(ROOT+"crypt.CryptExits");
                    call(exits,"openExits",pieces,manager,ctx.seed());
                    call(exits,"closeOpenDoors",pieces,manager,pools,ctx.seed());
                } else {
                    call(type(ROOT+"WindShrineDeadEnds"),"prune",pieces,manager,pools,ctx.seed());
                    if (!wing && !pieces.isEmpty()) {
                        var exits=type(ROOT+"WindShrineExits");
                        call(exits,"openExits",pieces,manager,call(exits,"center",pieces));
                    }
                }
                pieces.forEach(out::addPiece);
                return;
            }
        });
    }

    private static boolean matches(StructurePiece piece,String terminal) {
        if (!(piece instanceof PoolElementStructurePiece pool)
                || !(pool.getElement() instanceof SingleTemplateAccess access)) return false;
        return access.wayworks$template().left().filter(id->id.getNamespace().equals("goety")
                && (id.getPath().equals(terminal) || id.getPath().startsWith(terminal+"_"))).isPresent();
    }

    static Optional<WingDoors> locate(CustomLayouts.Profile p,GenerationContext ctx) {
        var resolver=call(type(ROOT+"WindShrinePlans$Resolver"),"of",ctx);
        int level=p.number("level",0),door=p.number("door",0),range=p.number("search_chunks",12);
        boolean crypt=p.data().has("level");
        var parent=(Optional<?>)(crypt ?
                call(type(ROOT+"crypt.CryptPlans"),"withDoorIn",resolver,ctx.chunkPos(),level,door,range) :
                call(type(ROOT+"WindShrinePlans"),"shrineWithDoorIn",resolver,ctx.chunkPos(),door,range));
        if (parent.isEmpty()) return Optional.empty();
        Object[] index=crypt ? new Object[]{level,door} : new Object[]{door};
        var opening=(Optional<?>)call(parent.get(),"door",index);
        if (opening.isEmpty()) return Optional.empty();
        var target=(BlockPos)call(opening.get(),"target");
        var facing=(Direction)call(opening.get(),"facing");
        var obstacles=((List<?>)call(parent.get(),"obstaclesFor",index)).stream().map(BoundingBox.class::cast).toList();
        for (var rotation : Rotation.values()) {
            if (rotation.rotate(Direction.NORTH)==facing.getOpposite())
                return Optional.of(new WingDoors(target.above(),rotation,obstacles));
        }
        return Optional.empty();
    }
}
