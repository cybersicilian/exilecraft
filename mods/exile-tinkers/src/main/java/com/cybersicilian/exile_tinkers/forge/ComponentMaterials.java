package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.matter.Material;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.matter.MaterialBlocks;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/** Resolve just the queried part on every use. Only material definitions can be cached. */
public final class ComponentMaterials {
    private ComponentMaterials() {}
    private static final Map<String,Optional<Material>> known=new HashMap<>();
    private static com.cybersicilian.exile.rules.chemistry.MakeupTable table;
    private static List<ForgeTable.Metal> metals;
    private static List<com.cybersicilian.exile_tinkers.act0.knapping.KnapTable.Stone> stones;
    private static final Map<String,String> SOLIDS=Map.of(
            "tconstruct:stone","minecraft:stone",
            "tconstruct:amethyst","minecraft:amethyst_block", "tconstruct:obsidian","minecraft:obsidian",
            "tconstruct:seared_stone","tconstruct:seared_bricks", "tconstruct:scorched_stone","tconstruct:scorched_bricks");

    static void init() {
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event)->clear());
    }
    private static synchronized void clear() { known.clear(); }

    public static Optional<Material> at(IToolStackView tool,int i) {
        if (!MaterialBlocks.ENABLED || i<0 || i>=tool.getMaterials().size()) return Optional.empty();
        return of(tool.getMaterials().get(i).getVariant().toString());
    }

    public static synchronized Optional<Material> of(String id) {
        if (!MaterialBlocks.ENABLED) return Optional.empty();
        var cuts=com.cybersicilian.exile_tinkers.act0.knapping.KnapTable.stones();
        if (table!=MakeupData.table() || metals!=ForgeTable.metals() || stones!=cuts) {
            stones=cuts;
            known.clear();
            table=MakeupData.table();
            metals=ForgeTable.metals();
        }
        return known.computeIfAbsent(id,ComponentMaterials::resolve);
    }

    private static Optional<Material> resolve(String id) {
        if (SOLIDS.containsKey(id)) return MakeupData.material(ResourceLocation.parse(SOLIDS.get(id)));
        // A carving recipe can keep a variant (e.g. basalt). Its display block need not be its stock.
        for (var stone:stones) {
            if (!stone.knappable() || !stone.material().equals(id)) continue;
            if (stone.items().size()==1) {
                var item=stone.items().getFirst();
                var direct=MakeupData.material(BuiltInRegistries.ITEM.getKey(item));
                if (direct.isPresent()) return direct;
                var display=MakeupData.material(BuiltInRegistries.BLOCK.getKey(stone.display()));
                return display.filter(m->m.makeup().elements().equals(MakeupData.of(item).elements()));
            }
        }
        if (id.equals("tconstruct:wood") || id.startsWith("tconstruct:wood#")) {
            String type=id.contains("#")?id.substring(id.indexOf('#')+1):"oak";
            if (!type.matches("[a-z_]+")) return Optional.empty();
            return MakeupData.material(ResourceLocation.parse("minecraft:"+type+"_planks"))
                    .filter(m->m.form()==Material.Form.TIMBER);
        }
        Material candidate=null;
        for (var metal:ForgeTable.metals()) {
            if (!metal.material().equals(id)) continue;
            var entries=BuiltInRegistries.ITEM.getTag(metal.tag());
            if (entries.isEmpty()) continue;
            for (var item:entries.get()) {
                var makeup=MakeupData.of(item.value());
                String ingot=BuiltInRegistries.ITEM.getKey(item.value()).toString();
                var m=Material.resolve(ingot,makeup,Material.Form.METAL);
                if (m.isEmpty()) continue;
                var measured=m.get();
                if (candidate!=null && !candidate.makeup().elements().equals(measured.makeup().elements()))
                    return Optional.empty();
                if (candidate==null || measured.id().compareTo(candidate.id())<0) candidate=measured;
            }
        }
        return Optional.ofNullable(candidate);
    }
}
