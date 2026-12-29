package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Offline regression probe. Runs on the core and game classpath without opening a world. */
public class FortProbe {
    private static void require(boolean ok,Object detail) {
        if (!ok) throw new AssertionError(detail);
    }

    public static void main(String[] files) throws Exception {
        int count=0, upgrades=0, broken=0;
        var jobs=new HashSet<FortPlan.Job>();
        var motions=new HashSet<FortPlan.Motion>();
        for (String file:files) {
            var path=Path.of(file);
            var id=ResourceLocation.parse("exile_core:fortifications/"+path.getFileName().toString().replace(".json",""));
            var data=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            var def=MultiblockDefinition.parse(id,data);
            var plan=FortPlan.parse(def);
            require(jobs.add(plan.job()) && motions.add(plan.motion()),id);
            var pattern=def.pattern();
            var ledger=BlockPlan.of(pattern,Optional.empty(),s -> List.of(),s -> true,s -> 0);
            require(ledger.complete() && ledger.cells().size()==pattern.cells(0).size()+1,id);
            for (int turn=0;turn<4;turn++) {
                var world=new HashMap<BlockPos,BlockInfo>();
                for (var c:pattern.cells(turn)) world.put(new BlockPos(c.dx(),c.dy(),c.dz()),
                        BlockInfo.of(pattern.keys().get(c.key()).getFirst().value()));
                require(pattern.match((x,y,z)->world.getOrDefault(new BlockPos(x,y,z),BlockInfo.AIR),turn)
                        .orElseThrow().rotation()==turn,id);
                require(!plan.surfaces().get(turn).isEmpty(),id);
                for (var e:plan.surfaces().get(turn).entrySet()) {
                    var source=plan.surfaces().getFirst().get(e.getKey());
                    for (int i=0;i<turn;i++) source=new BlockPos(-source.getZ(),source.getY(),source.getX());
                    require(source.equals(e.getValue()) && world.containsKey(source),id+" surface "+e.getKey());
                }
                var base=plan.inspect(turn,c->world.get(new BlockPos(c.dx(),c.dy(),c.dz())));
                require(base.missing()==0 && base.works() && base.effects().isEmpty(),id);
                for (char k:new char[]{'!', 'M','O','U','K'}) {
                    if (!pattern.keys().containsKey(k)) continue;
                    var damage=plan.inspect(turn,c->c.key()==k?BlockInfo.AIR:world.get(new BlockPos(c.dx(),c.dy(),c.dz())));
                    require(damage.firstFault()!=null && damage.missing()==1,id+" "+k);
                    require(switch(k) {
                        case 'O' -> damage.works() && damage.range(plan.range())<plan.range();
                        case 'K' -> damage.works() && damage.interval(plan.interval())>plan.interval();
                        default -> !damage.works();
                    },id+" "+k);
                    broken++;
                }
                for (var socket:plan.sockets().entrySet()) {
                    var upgrade=plan.inspect(turn,c->c.key()==socket.getKey()?BlockInfo.of(socket.getValue().block().toString()):
                            world.get(new BlockPos(c.dx(),c.dy(),c.dz())));
                    require(upgrade.missing()==0 && upgrade.effects().equals(Set.of(socket.getValue().effect())),id);
                    upgrades++;
                }
                require(!plan.inspect(turn,c->BlockInfo.AIR).works(),id);
                require(base.equals(plan.inspect(turn,c->world.get(new BlockPos(c.dx(),c.dy(),c.dz())))),id);
                count++;
            }
        }
        require(jobs.size()==FortPlan.Job.values().length,count);
        System.out.println(count+" rotations and repairs, "+upgrades+" upgrades, "+broken+" component faults");
    }
}
