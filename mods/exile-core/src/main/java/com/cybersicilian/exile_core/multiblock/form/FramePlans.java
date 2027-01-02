package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.Set;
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
                         Map<Direction,List<FrameAssembly.Site>> sites,
                         InterfacePlan savedRing,MultiblockDefinition savedVariant) {}
    private static volatile Index index=new Index(Map.of(),Map.of(),Map.of(),null,null);

    static List<FrameAssembly.Site> sites(Direction side) {
        return index.sites().getOrDefault(side,List.of());
    }

    static Map<ResourceLocation,InterfacePlan> read(ResourceManager manager,
                                                     Map<ResourceLocation,MultiblockDefinition> definitions,String table) {
        var file=manager.getResource(ResourceLocation.parse("exile_core:exile/"+table+".json"));
        Map<ResourceLocation,InterfacePlan> next=new HashMap<>();
        if (file.isPresent()) try (var reader=file.get().openAsReader()) {
            Gson gson=new Gson();
            for (var e:JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var id=ResourceLocation.parse(e.getKey());
                var def=definitions.get(id);
                if (def==null) continue;
                var value=e.getValue();
                var pattern=eligible(def);
                if (table.equals("legacy_reactor_frames") && id.equals(
                        com.cybersicilian.exile_core.power.fusion.FusionReactor.ID)
                        && List.of(BlockMatcher.parse("oritech:reactor_energy_port")).equals(pattern.keys().get('O'))) {
                    // Only the old in-plane support drawing used the item-only outlet label.
                    // Keep all saved block states and receipts intact and match every other key.
                    var choices=value.getAsJsonObject().getAsJsonObject("choices");
                    var outlet=choices==null?null:choices.getAsJsonArray("O");
                    if (outlet!=null && outlet.size()==1 && outlet.get(0).getAsString().equals("oritech:flux_gate"))
                        outlet.set(0,new com.google.gson.JsonPrimitive("oritech:reactor_energy_port"));
                }
                var p=gson.fromJson(value,InterfacePlan.class);
                if (p.matches(pattern)) next.put(id,p);
                else com.cybersicilian.exile_core.ExileCore.LOGGER.warn(
                        "Changed structural pattern or material alternatives for {}, keeping original construction",id);
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid Machine Frame table",ex);
        }
        return next;
    }

    public static void reload(ResourceManager manager, Map<ResourceLocation,MultiblockDefinition> definitions) {
        var next=read(manager,definitions,"interface_frames");
        SiteFrames.reload(manager,definitions);
        NativeFrames.reload(manager);
        var variants=new HashMap<ResourceLocation,MultiblockDefinition>();
        var sites=new EnumMap<Direction,List<FrameAssembly.Site>>(Direction.class);
        next.forEach((id,plan)->{
            var variant=compile(definitions.get(id),plan);
            variants.put(id,variant);
            if (!FrameBenefits.structural(id)) return;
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
        var reactor=com.cybersicilian.exile_core.power.fusion.FusionReactor.ID;
        var prior=read(manager,definitions,"legacy_reactor_frames").get(reactor);
        // The old wall replacement is used only to decode a paid, existing assembly.
        // It is never a selectable pattern, drawing, formation site or alternative.
        index=new Index(Map.copyOf(next),Map.copyOf(variants),Map.copyOf(sites),prior,
                prior==null?null:compile(definitions.get(reactor),prior));
    }

    static InterfacePlan get(ResourceLocation id, FormSpec spec) {
        var p=index.plans().get(id);
        if (p==null) return null;
        if (!spec.parts().values().containsAll(p.ports().values())) return null;
        if (!p.frame().equals("@") && !bearing(p,spec,p.frame())) return null;
        for (var additional:p.members()) if (!bearing(p,spec,additional)) return null;
        return p;
    }

    static boolean legacyRingAvailable() {
        return index.savedRing()!=null && index.savedVariant()!=null;
    }

    static boolean originalRing(FormedMachine m) {
        return com.cybersicilian.exile_core.power.fusion.FusionReactor.ID.equals(m.definition())
                && m instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty()
                && master.frameOffsets().stream().allMatch(offset->offset.getY()==0);
    }
    static InterfacePlan fitted(FormedMachine m) {
        return originalRing(m)?index.savedRing():get(m.definition(),m.spec());
    }
    static MultiblockDefinition fittedVariant(FormedMachine m,MultiblockDefinition base) {
        return originalRing(m)?index.savedVariant():alternative(base,m.spec());
    }

    private static boolean bearing(InterfacePlan plan,FormSpec spec,String key) {
        char mark=key.charAt(0);
        String role=spec.partOf(mark,plan.controller().charAt(0));
        if (spec.keep().contains(mark) || plan.ports().containsValue(role)) return false;
        // Old plans only name simple frame, footing, stake or post keys.
        if (plan.structural().isEmpty()) return Set.of("frame","footing","post","stakes").contains(role);
        if (!role.equals(plan.structural().get(key))) return false;
        return Set.of("frame","footing","post","stakes","floor","base","legs","tower").contains(role)
                || ("glazing".equals(role) && "greenhouse".equals(spec.group()) && mark=='P');
    }

    static InterfacePlan.Offset offset(BlockPos o) { return new InterfacePlan.Offset(o.getX(),o.getY(),o.getZ()); }

    /** Choosing a pattern for a new strike is separate from reconstructing a paid save. */
    static MultiblockDefinition construction(MultiblockDefinition def, FormSpec spec) {
        return FrameBenefits.structural(def.id()) ? alternative(def,spec) : null;
    }

    static MultiblockDefinition alternative(MultiblockDefinition def, FormSpec spec) {
        return get(def.id(),spec)==null ? null : index.variants().get(def.id());
    }

    /** Legacy containers and saves retain their original access. Dedicated
     * bins for block products require a worker crate or a machine hopper.
     * Intersect with the pack's declared options, never add a matcher. */
    static MultiblockPattern eligible(MultiblockDefinition def) {
        var base=def.pattern();
        if (!def.properties().has("bulk_bins")) return base;
        var keys=new HashMap<>(base.keys());
        for (var symbol:def.properties().getAsJsonArray("bulk_bins")) {
            char k=symbol.getAsString().charAt(0);
            var containers=keys.getOrDefault(k,List.of()).stream().filter(m->m.kind()==BlockMatcher.Kind.EXACT
                    && (m.value().equals("exile_core:work_crate") || m.value().equals("minecraft:hopper"))).toList();
            keys.put(k,containers);
        }
        return new MultiblockPattern(base.layers(),base.controller(),Map.copyOf(keys),base.addonSlots(),base.addons());
    }

    static MultiblockDefinition compile(MultiblockDefinition def, InterfacePlan p) {
        var base=eligible(def);
        var keys=new HashMap<>(base.keys());
        keys.put(p.frame().charAt(0),p.grades().stream()
                .map(g -> BlockMatcher.parse("exile_core:"+g+"_machine_frame")).toList());
        var variant=new MultiblockPattern(p.layers(),base.controller(),Map.copyOf(keys),base.addonSlots(),base.addons());
        return new MultiblockDefinition(def.id(),variant,def.recheckTicks(),def.properties(),def.upgrades(),def.act());
    }
}
