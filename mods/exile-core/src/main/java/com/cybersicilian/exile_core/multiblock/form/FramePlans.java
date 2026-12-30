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
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** A complete alternative pattern. Never add a module matcher to a generic material key.
 * Geometry, behaviour ID and the previously selected pattern's paid working parts stay fixed. */
public final class FramePlans {
    private FramePlans() {}
    private static volatile Map<ResourceLocation,InterfacePlan> plans=Map.of();

    public static void reload(ResourceManager manager, Map<ResourceLocation,MultiblockDefinition> definitions) {
        var file=manager.getResource(ResourceLocation.parse("exile_core:exile/interface_frames.json"));
        Map<ResourceLocation,InterfacePlan> next=new HashMap<>();
        if (file.isPresent()) try (var reader=file.get().openAsReader()) {
            Gson gson=new Gson();
            for (var e:JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var id=ResourceLocation.parse(e.getKey());
                var def=definitions.get(id);
                if (def==null) continue;
                var p=gson.fromJson(e.getValue(),InterfacePlan.class);
                var pattern=def.pattern();
                if (pattern.layers().equals(p.layers()) && pattern.controller()==p.controller().charAt(0)
                        && pattern.keys().containsKey(p.frame().charAt(0))) next.put(id,p);
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid Machine Frame table",ex);
        }
        plans=Map.copyOf(next);
    }

    static InterfacePlan get(ResourceLocation id, FormSpec spec) {
        var p=plans.get(id);
        if (p==null) return null;
        char key=p.frame().charAt(0);
        return !spec.keep().contains(key) && "frame".equals(spec.parts().get(key))
                && spec.parts().values().containsAll(p.ports().values()) ? p : null;
    }

    static InterfacePlan.Offset offset(BlockPos o) { return new InterfacePlan.Offset(o.getX(),o.getY(),o.getZ()); }

    static MultiblockDefinition alternative(MultiblockDefinition def, FormSpec spec) {
        var p=get(def.id(),spec);
        if (p==null) return null;
        var base=def.pattern();
        var keys=new HashMap<>(base.keys());
        keys.put(p.frame().charAt(0),Arrays.stream(MachineFrame.GRADES)
                .map(g -> BlockMatcher.parse("exile_core:"+g+"_machine_frame")).toList());
        var variant=new MultiblockPattern(base.layers(),base.controller(),Map.copyOf(keys),base.addonSlots(),base.addons());
        return new MultiblockDefinition(def.id(),variant,def.recheckTicks(),def.properties(),def.upgrades(),def.act());
    }
}
