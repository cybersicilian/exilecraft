package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.matter.Material;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.matter.Experiments;
import com.cybersicilian.exile_core.matter.MaterialBlocks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/** A bonded wear surface is a component of one head. Never alters native material ids or grants a trait. */
public final class HeadFacings implements Experiments.Facing {
    private static final String LOOSE="exile_tinkers:bonded_face_v1";

    public static void init() {
        if (!MaterialBlocks.ENABLED) return;
        ComponentMaterials.init();
        MakeupData.toolComposition(HeadFacings::composition);
        Experiments.facing(new HeadFacings());
        com.cybersicilian.exile_core.matter.LabBench.parts(LabParts::read,new HeadFacings());
        MaterialBlocks.cutting(HeadFacings::cutting);
    }
    private static ResourceLocation slot(int i) { return ExileTinkers.id("bonded_face_v1/"+i); }

    private static String faceAt(ToolStack tool,int i) {
        return Objects.requireNonNullElse(tool.getPersistentData().getString(slot(i)),"");
    }

    private static Makeup composition(ItemStack stack) {
        if (stack.getItem() instanceof slimeknights.tconstruct.library.tools.part.IToolPart) {
            var id = slimeknights.tconstruct.library.tools.part.IMaterialItem.getMaterialFromStack(stack);
            return ComponentMaterials.of(id.toString()).map(Material::makeup).orElse(Makeup.NONE);
        }
        if (!built(stack)) return Makeup.NONE;
        var tool = ToolStack.from(stack);
        var elements = new LinkedHashSet<String>();
        for (int i = 0; i < tool.getMaterials().size(); i++) {
            var part = ComponentMaterials.at(tool, i);
            if (part.isEmpty()) return Makeup.NONE;
            elements.addAll(part.get().makeup().elements());
            // A lab facing may store only its wear class, with no chemical identity.
            resolve(tool, i, faceAt(tool, i)).ifPresent(surface -> {
                for (String symbol : surface.makeup().elements()) {
                    if (!symbol.equals("?")) elements.add(symbol);
                }
            });
        }
        return Makeup.of(List.of(), List.copyOf(elements));
    }

    private static int head(ToolStack tool) {
        var types=ToolMaterialHook.stats(tool.getDefinition());
        for (int i=0;i<Math.min(types.size(),tool.getMaterials().size());i++)
            if (HeadMaterialStats.ID.equals(types.get(i))) return i;
        return -1;
    }

    private static boolean built(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IModifiable && ToolStack.isInitialized(stack);
    }

    /** Describe visible physical responses only. Do not expose forge records, recipes or world predictions. */
    @Override public List<String> examine(ItemStack stack) {
        if (!MaterialBlocks.ENABLED || stack.isEmpty()) return List.of();
        if (!built(stack)) {
            if (!(stack.getItem() instanceof slimeknights.tconstruct.library.tools.part.IToolPart)) return List.of();
            var id=slimeknights.tconstruct.library.tools.part.IMaterialItem.getMaterialFromStack(stack);
            return List.of(describe("Loose part",ComponentMaterials.of(id.toString())));
        }
        var tool=ToolStack.from(stack);
        var types=slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook.parts(tool.getDefinition());
        var rows=new ArrayList<String>();
        for (int i=0;i<Math.min(16,tool.getMaterials().size());i++) {
            String part=i<types.size() && types.get(i) instanceof net.minecraft.world.item.Item item
                    ?net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath().replace('_',' '):"part";
            String label=(i+1)+" · "+part;
            var surface=resolve(tool,i,faceAt(tool,i));
            rows.add(describe(label,ComponentMaterials.at(tool,i))
                    +surface.map(m->" · "+m.form().name().toLowerCase(Locale.ROOT)+" facing").orElse(""));
        }
        return List.copyOf(rows);
    }

    private static String describe(String part,Optional<Material> resolved) {
        return part+resolved.map(m->" · "+m.form().name().toLowerCase(Locale.ROOT)
                +(m.conductivity()>=.2?" · conductive":" · low conduction")
                +(m.flex()>.5?" · flexible":" · stiff")).orElse(" · unresolved");
    }

    @Override public Optional<Material> backing(ItemStack stack) {
        if (!built(stack)) return Optional.empty();
        var tool=ToolStack.from(stack);
        int i=head(tool);
        if (i<0 || tool.isBroken() || !faceAt(tool,i).isEmpty()) return Optional.empty();
        return ComponentMaterials.at(tool,i).filter(m->m.form()==Material.Form.METAL);
    }

    @Override public boolean apply(ItemStack stack,Material face) {
        if (backing(stack).isEmpty() || !(face.form()==Material.Form.BRICK || face.form()==Material.Form.FIRED
                || face.form()==Material.Form.GLASS)) return false;
        ToolStack tool=ToolStack.from(stack);
        int i=head(tool);
        tool.getPersistentData().putString(slot(i),tool.getMaterials().get(i).getVariant()+"|"+face.id());
        tool.updateStack(stack);
        return true;
    }

    private static Optional<Material> resolve(ToolStack tool,int i,String raw) {
        if (i<0 || i>=tool.getMaterials().size()) return Optional.empty();
        String prefix=tool.getMaterials().get(i).getVariant()+"|";
        if (!raw.startsWith(prefix)) return Optional.empty();
        ResourceLocation id=ResourceLocation.tryParse(raw.substring(prefix.length()));
        if (id==null) return Optional.empty();
        if (id.getNamespace().equals("exile_core") && id.getPath().startsWith("facing/"))
            return LabParts.face(id);
        return MakeupData.material(id)
                .filter(m->m.form()==Material.Form.BRICK || m.form()==Material.Form.FIRED || m.form()==Material.Form.GLASS);
    }

    /** Same-material replacements must also remove the old surface. Leave unrelated slot data untouched. */
    static boolean replace(ToolStack tool,int i,ItemStack part) {
        if (!MaterialBlocks.ENABLED) return false;
        String prior=faceAt(tool,i);
        String raw=part.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString(LOOSE);
        if (resolve(tool,i,raw).isEmpty()) raw="";
        if (raw.equals(prior)) return false;
        if (raw.isEmpty()) tool.getPersistentData().remove(slot(i));
        else tool.getPersistentData().putString(slot(i),raw);
        return true;
    }

    public static void recover(ToolStack tool,int i,ItemStack part) {
        if (!MaterialBlocks.ENABLED) return;
        String raw=faceAt(tool,i);
        if (resolve(tool,i,raw).isPresent()) CustomData.update(DataComponents.CUSTOM_DATA,part,t->t.putString(LOOSE,raw));
    }

    static double cutting(ItemStack stack,Material target) {
        if (!built(stack)) return 1;
        var tool=ToolStack.from(stack);
        int i=head(tool);
        if (i<0 || tool.isBroken()) return 1;
        var surface=resolve(tool,i,faceAt(tool,i));
        if (surface.isPresent()) return Math.clamp(1+.5*(surface.get().work(false)-target.work(false)),.9,1.12);
        return ComponentMaterials.at(tool,i).map(edge->Math.clamp(
                1+.3*(edge.work(false)-target.work(false))+.08*(edge.resilience()-.5),.9,1.08)).orElse(1d);
    }
}
