package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.matter.Material;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.matter.Experiments;
import com.cybersicilian.exile_core.matter.MaterialBlocks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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
        Experiments.facing(new HeadFacings());
        MaterialBlocks.cutting(HeadFacings::cutting);
    }
    private static ResourceLocation slot(int i) { return ExileTinkers.id("bonded_face_v1/"+i); }

    private static String faceAt(ToolStack tool,int i) {
        return Objects.requireNonNullElse(tool.getPersistentData().getString(slot(i)),"");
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

    @Override public Optional<Material> backing(ItemStack stack) {
        if (!built(stack)) return Optional.empty();
        var tool=ToolStack.from(stack);
        int i=head(tool);
        if (i<0 || tool.isBroken() || !faceAt(tool,i).isEmpty()) return Optional.empty();
        String material=tool.getMaterials().get(i).getId().toString();
        for (var metal:ForgeTable.metals()) {
            if (!metal.material().equals(material)) continue;
            var ingots=BuiltInRegistries.ITEM.getTag(metal.tag());
            if (ingots.isEmpty()) continue;
            for (var item:ingots.get()) {
                var m=Material.resolve(BuiltInRegistries.ITEM.getKey(item.value()).toString(),MakeupData.of(item.value()));
                if (m.isPresent()) return m;
            }
        }
        return Optional.empty();
    }

    @Override public boolean apply(ItemStack stack,Material face) {
        if (backing(stack).isEmpty()) return false;
        ToolStack tool=ToolStack.from(stack);
        int i=head(tool);
        tool.getPersistentData().putString(slot(i),tool.getMaterials().get(i).getId()+"|"+face.id());
        tool.updateStack(stack);
        return true;
    }

    private static Optional<Material> resolve(ToolStack tool,int i,String raw) {
        if (i<0 || i>=tool.getMaterials().size()) return Optional.empty();
        String prefix=tool.getMaterials().get(i).getId()+"|";
        if (!raw.startsWith(prefix)) return Optional.empty();
        ResourceLocation id=ResourceLocation.tryParse(raw.substring(prefix.length()));
        if (id==null) return Optional.empty();
        return Material.resolve(id.toString(),MakeupData.of(id))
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
        return resolve(tool,i,faceAt(tool,i))
                .map(face->Math.clamp(1+.5*(face.work(false)-target.work(false)),.9,1.12)).orElse(1d);
    }
}
