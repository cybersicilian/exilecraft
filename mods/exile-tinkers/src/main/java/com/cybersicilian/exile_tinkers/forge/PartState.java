package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_core.chemistry.ShardBath;
import com.cybersicilian.exile_core.matter.MaterialBlocks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vessel.Vessels;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/** Only copy the durable components of the actual input. Never serialize an inventory, store, modifier list or stack. */
public final class PartState {
    private PartState() {}
    private static ResourceLocation key(int slot) { return ExileTinkers.id("part_state_v1/"+slot); }

    public static boolean matches(ToolStack tool,int i,ItemStack part) {
        var types=ToolPartsHook.parts(tool.getDefinition());
        return i>=0 && i<types.size() && i<tool.getMaterials().size() && !part.isEmpty()
                && part.getItem()==types.get(i) && tool.getMaterials().get(i).getVariant().toString()
                    .equals(IMaterialItem.getMaterialFromStack(part).toString());
    }

    /** Replace even when the two materials match. No record on a legacy build means unknown. */
    public static boolean record(ToolStack tool,int i,ItemStack part) {
        if (!MaterialBlocks.ENABLED) return false;
        var data=tool.getPersistentData();
        var key=key(i);
        boolean changed=data.contains(key,Tag.TAG_COMPOUND);
        if (changed) data.remove(key);
        boolean valid=matches(tool,i,part);
        changed|=HeadFacings.replace(tool,i,valid?part:ItemStack.EMPTY);
        if (!valid) return changed;
        CompoundTag payload=new CompoundTag();
        var forged=part.get(Forge.FORGED.get());
        var cut=part.get(Forge.CARVED.get());
        if (forged!=null) payload.put("stamp",Forged.CODEC.encodeStart(NbtOps.INSTANCE,forged).getOrThrow());
        if (cut!=null) payload.put("cut",Carved.CODEC.encodeStart(NbtOps.INSTANCE,cut).getOrThrow());
        if (payload.isEmpty()) return changed;
        payload.putString("variant",tool.getMaterials().get(i).getVariant().toString());
        data.put(key,payload);
        return true;
    }

    // The station has already changed the material by this point. Read the previous stamp
    // from the recorded slot, never from the new material or from an unrelated upgrade.
    private static Optional<Forged> stamp(ToolStack tool,int i) {
        var data=tool.getPersistentData();
        if (!data.contains(key(i),Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag payload=data.get(key(i),(tag,name)->tag.getCompound(name));
        if (payload==null || !payload.contains("stamp")) return Optional.empty();
        return Forged.CODEC.parse(NbtOps.INSTANCE,payload.get("stamp")).result();
    }

    private static Set<slimeknights.tconstruct.library.modifiers.ModifierId> traits(ToolStack tool) {
        var ids=new HashSet<slimeknights.tconstruct.library.modifiers.ModifierId>();
        boolean temper=false,fold=false;
        for (int i=0;i<tool.getMaterials().size() && (!temper || !fold);i++) {
            var f=stamp(tool,i);
            if (f.isEmpty()) continue;
            if (!temper) temper=f.get().temper().map(ForgedTools::temperModifier).map(ids::add).orElse(false);
            if (!fold) fold=f.get().fold().map(Folds::modifier).map(ids::add).orElse(false);
        }
        return ids;
    }

    static boolean swap(ToolStack tool,int index,ItemStack part) {
        if (!MaterialBlocks.ENABLED || !matches(tool,index,part)) return false;
        var before=traits(tool);
        if (!record(tool,index,part)) return false;
        var after=traits(tool);
        for (var id:before) if (!after.contains(id) && tool.getUpgrades().getLevel(id)>0)
            tool.removeModifier(id,1);
        for (var id:after) if (!before.contains(id) && tool.getUpgrades().getLevel(id)==0)
            tool.addModifier(id,1);
        return true;
    }

    /** The caller owns quantity, broken-part eligibility and payout. */
    public static ItemStack recover(ItemStack host,ToolStack tool,int i,ItemStack part) {
        if (!MaterialBlocks.ENABLED || !matches(tool,i,part)) return part;
        var data=tool.getPersistentData();
        if (data.contains(key(i),Tag.TAG_COMPOUND)) {
            CompoundTag payload=data.get(key(i),(tag,name)->tag.getCompound(name));
            if (payload!=null && payload.getString("variant").equals(tool.getMaterials().get(i).getVariant().toString())) {
                if (payload.contains("stamp")) Forged.CODEC.parse(NbtOps.INSTANCE,payload.get("stamp")).result()
                        .ifPresent(f->part.set(Forge.FORGED.get(),f));
                if (payload.contains("cut")) Carved.CODEC.parse(NbtOps.INSTANCE,payload.get("cut")).result()
                        .ifPresent(c->part.set(Forge.CARVED.get(),c));
            }
        }
        var marks=host.get(Forge.PART_MARKS.get());
        if (marks!=null && marks.byIndex().containsKey(i)) part.set(Forge.CARVED.get(),marks.byIndex().get(i));
        if (part.is(Vessels.FOCUS_CRYSTAL.get())) ShardBath.carry(host,part);
        HeadFacings.recover(tool,i,part);
        return part;
    }

    public static void surface(ItemStack host,int i,ItemStack part) {
        if (!MaterialBlocks.ENABLED) return;
        var marks=new HashMap<>(host.getOrDefault(Forge.PART_MARKS.get(),new Carved.Parts(Map.of())).byIndex());
        marks.remove(i);
        if (part.has(Forge.CARVED.get())) marks.put(i,part.get(Forge.CARVED.get()));
        if (marks.isEmpty()) host.remove(Forge.PART_MARKS.get());
        else host.set(Forge.PART_MARKS.get(),new Carved.Parts(marks));
        if (part.is(Vessels.FOCUS_CRYSTAL.get())) {
            host.remove(ShardBath.DOPED.get());
            ShardBath.carry(part,host);
        }
    }

    /** A vise craft calls updateInputs directly and never fires the native station craft event. */
    public static Set<Integer> replaceFromVise(ItemStack before,ItemStack after,List<ItemStack> inputs,
                                                boolean nativePartSwap) {
        if (!MaterialBlocks.ENABLED || !before.is(after.getItem()) || !ToolStack.isInitialized(before)
                || !ToolStack.isInitialized(after)) return Set.of();
        var old=ToolStack.from(before).getMaterials();
        var tool=ToolStack.from(after);
        var current=tool.getMaterials();
        Set<Integer> used=new HashSet<>(), swapped=new HashSet<>();
        for (int i=0;i<Math.min(old.size(),current.size());i++) {
            if (old.get(i).getVariant().equals(current.get(i).getVariant())) continue;
            for (int j=0;j<inputs.size();j++) {
                var part=inputs.get(j);
                if (used.contains(j) || !matches(tool,i,part)) continue;
                used.add(j);
                swapped.add(i);
                PartGrades.swap(tool,i,part);
                tool.rebuildStats();
                tool.updateStack(after);
                surface(after,i,part);
                break;
            }
        }
        // If the station explicitly accepts a swap of like stock, a material list diff alone
        // cannot find it. Never interpret a repair kit or a modifier recipe as a payout.
        if (nativePartSwap && swapped.isEmpty()) {
            var types=ToolPartsHook.parts(tool.getDefinition());
            for (int j=0;j<inputs.size();j++) {
                var part=inputs.get(j);
                if (part.isEmpty()) continue;
                int i=j<types.size() && types.get(j)==part.getItem()?j:types.indexOf(part.getItem());
                if (!matches(tool,i,part)) continue;
                swapped.add(i);
                PartGrades.swap(tool,i,part);
                tool.rebuildStats();
                tool.updateStack(after);
                surface(after,i,part);
                break;
            }
        }
        return swapped;
    }
}
