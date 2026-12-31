package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import net.minecraft.core.Direction;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** A complete alternative pattern. Never add a module matcher to a generic material key.
 * Geometry, behaviour ID and the previously selected pattern's paid working parts stay fixed. */
public final class FramePlans {
    private FramePlans() {}
    private record Index(Map<ResourceLocation,InterfacePlan> plans,
                         Map<ResourceLocation,MultiblockDefinition> variants,
                         Map<Direction,List<FrameAssembly.Site>> sites) {}
    private static volatile Index index=new Index(Map.of(),Map.of(),Map.of());

    static List<FrameAssembly.Site> sites(Direction side) {
        return index.sites().getOrDefault(side,List.of());
    }

    public static void reload(ResourceManager manager, Map<ResourceLocation,MultiblockDefinition> definitions) {
        var file=manager.getResource(ResourceLocation.parse("exile_core:exile/interface_frames.json"));
        Map<ResourceLocation,InterfacePlan> next=new HashMap<>();
        Map<ResourceLocation,Integer> minimumGrades = new HashMap<>();
        if (file.isPresent()) try (var reader=file.get().openAsReader()) {
            Gson gson=new Gson();
            for (var e:JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var id=ResourceLocation.parse(e.getKey());
                var def=definitions.get(id);
                if (def==null) continue;
                var p=gson.fromJson(e.getValue(),InterfacePlan.class);
                // The four legacy profiles accept every grade. New profiles can specify
                // a load-bearing minimum without changing the rack or the saved pattern.
                var data=e.getValue().getAsJsonObject();
                if (data.has("minimum_grade")) {
                    int grade=Arrays.asList(MachineFrame.GRADES).indexOf(data.get("minimum_grade").getAsString());
                    if (grade<0) throw new IllegalArgumentException("Unregistered frame grade for "+id);
                    minimumGrades.put(id,grade);
                }
                var pattern=def.pattern();
                if (pattern.layers().equals(p.layers()) && pattern.controller()==p.controller().charAt(0)
                        && pattern.keys().containsKey(p.frame().charAt(0))) next.put(id,p);
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid Machine Frame table",ex);
        }
        var variants=new HashMap<ResourceLocation,MultiblockDefinition>();
        var sites=new EnumMap<Direction,List<FrameAssembly.Site>>(Direction.class);
        next.forEach((id,plan)->{
            var variant=compile(definitions.get(id),plan,minimumGrades.getOrDefault(id,0));
            variants.put(id,variant);
            var pattern=variant.pattern();
            var controller=pattern.keys().get(pattern.controller());
            if (controller==null || controller.isEmpty()) return;
            for (int r=0;r<4;r++) {
                var bounds=pattern.bounds(r);
                for (var cell:pattern.cellsOf(plan.frame().charAt(0),r)) {
                    var offset=new BlockPos(cell.dx(),cell.dy(),cell.dz());
                    for (var face:Direction.Plane.HORIZONTAL) {
                        if (!plan.allows(offset(offset),r,"panel",face.getStepX(),face.getStepZ())) continue;
                        sites.computeIfAbsent(face,k->new ArrayList<>()).add(new FrameAssembly.Site(
                                id,plan,pattern,r,offset,bounds,controller));
                    }
                }
            }
        });
        sites.replaceAll((side,list)->List.copyOf(list));
        index=new Index(Map.copyOf(next),Map.copyOf(variants),Map.copyOf(sites));
    }

    static InterfacePlan get(ResourceLocation id, FormSpec spec) {
        var p=index.plans().get(id);
        if (p==null) return null;
        char key=p.frame().charAt(0);
        return !spec.keep().contains(key) && "frame".equals(spec.parts().get(key))
                && spec.parts().values().containsAll(p.ports().values()) ? p : null;
    }

    static InterfacePlan.Offset offset(BlockPos o) { return new InterfacePlan.Offset(o.getX(),o.getY(),o.getZ()); }

    static MultiblockDefinition alternative(MultiblockDefinition def, FormSpec spec) {
        return get(def.id(),spec)==null ? null : index.variants().get(def.id());
    }

    private static MultiblockDefinition compile(MultiblockDefinition def, InterfacePlan p, int minimum) {
        var base=def.pattern();
        var keys=new HashMap<>(base.keys());
        keys.put(p.frame().charAt(0),Arrays.stream(MachineFrame.GRADES).skip(minimum)
                .map(g -> BlockMatcher.parse("exile_core:"+g+"_machine_frame")).toList());
        var variant=new MultiblockPattern(base.layers(),base.controller(),Map.copyOf(keys),base.addonSlots(),base.addons());
        return new MultiblockDefinition(def.id(),variant,def.recheckTicks(),def.properties(),def.upgrades(),def.act());
    }
}
