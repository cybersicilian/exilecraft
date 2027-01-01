package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.spellcraft.WandParts.*;
import com.cybersicilian.exile_core.chemistry.ShardBath;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.deck.WandCheck;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.*;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.jewel.Jewelry;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/** Exact stump bills. Preview methods work only on copies. The bench owns consumption, cancellation and delivery. */
final class FittingPlans implements PlanSource {
    static boolean vessel(ItemStack stack) { return stack.getItem() instanceof VesselItem && stack.getCount()==1; }
    static boolean plain(ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem();
    }
    private static String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
    @Override public boolean starts(ItemStack stack) {
        return vessel(stack) || plain(stack) && id(stack).equals(WandFittings.BLANK);
    }
    @Override public boolean lays(ItemStack stack,List<ItemStack> laid) {
        if (laid.isEmpty()) return starts(stack);
        if (vessel(laid.getFirst())) return laid.size()==1 && plain(stack)
                && (stack.is(Items.FLINT) || stack.getItem() instanceof WandFittings.Piece);
        if (!plain(stack) || !id(laid.getFirst()).equals(WandFittings.BLANK)) return false;
        for (Part p:Part.values()) {
            var bill=WandFittings.materials(p);
            if (laid.size()<bill.size() && bill.get(laid.size()).equals(id(stack)) && matches(laid,bill)) return true;
        }
        return false;
    }
    private boolean matches(List<ItemStack> laid,List<String> bill) {
        if (laid.size()>bill.size()) return false;
        for (int i=0;i<laid.size();i++)
            if (!plain(laid.get(i)) || !bill.get(i).equals(id(laid.get(i)))) return false;
        return true;
    }
    @Override public List<Plan> plans(Level level,List<ItemStack> laid) {
        if (laid.isEmpty() || laid.stream().anyMatch(s -> s.getCount()!=1)) return List.of();
        var first=laid.getFirst();
        if (!vessel(first)) {
            if (!WandFittings.BLANK.equals(id(first))) return List.of();
            for (Part p:Part.values()) {
                var bill=WandFittings.materials(p);
                if (laid.size()==bill.size() && matches(laid,bill))
                    return List.of(new Joint("cut_"+p.id(),laid,WandFittings.item(p),ItemStack.EMPTY,p));
            }
            return List.of();
        }
        if (laid.size()!=2 || first.has(Vessels.FOUND_DECK.get())) return List.of();
        var fitting=laid.getLast();
        var parts=WandFittings.read(first).orElse(null);
        if (parts==null) return List.of();
        if (ToolPlans.isPart(fitting)) return recut(laid);
        if (!plain(fitting)) return List.of();
        var choices=new ArrayList<Plan>();
        if (fitting.is(Items.FLINT)) {
            for (var part:parts.parts()) swap(choices,laid,parts,part,null);
        } else if (fitting.getItem() instanceof WandFittings.Piece piece && !parts.has(piece.part)) {
            Part next=piece.part;
            if (next.place==Place.SOCKET) {
                swap(choices,laid,parts,null,next);
                for (var old:parts.parts()) if (old.place==Place.SOCKET) swap(choices,laid,parts,old,next);
            } else swap(choices,laid,parts,parts.at(next.place).orElse(null),next);
        }
        return choices;
    }
    private static void swap(List<Plan> choices,List<ItemStack> laid,Build before,Part old,Part next) {
        before.replace(old,next).ifPresent(after -> {
            ItemStack result=laid.getFirst().copy();
            WandFittings.write(result,after);
            var frame=WandFittings.frame(result,((VesselItem)result.getItem()).staff());
            if (after.sockets()>frame.limits().sockets()) return;
            String name=old==null?"add_"+next.id():"lift_"+old.id()+(next==null?"":"_for_"+next.id());
            choices.add(new Joint(name,laid,result,old==null?ItemStack.EMPTY:WandFittings.item(old),next));
        });
    }

    /** Read the actual Tinkers cut, including its bath and carving, without rebuilding the original tool. */
    static List<ItemStack> cuts(ItemStack vessel) {
        var tool=Vessels.readTool(vessel);
        var types=ToolPartsHook.parts(tool.getDefinition());
        var materials=tool.getMaterials();
        var marks=vessel.get(Forge.PART_MARKS.get());
        var out=new ArrayList<ItemStack>();
        for (int i=0;i<Math.min(types.size(),materials.size());i++) {
            var part=types.get(i);
            var stack=part.withMaterial(materials.get(i).getVariant());
            if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
                com.cybersicilian.exile_tinkers.forge.PartState.recover(vessel,tool,i,stack);
            } else {
                if (part==Vessels.FOCUS_CRYSTAL.get()) ShardBath.carry(vessel,stack);
                if (marks!=null && marks.byIndex().containsKey(i)) stack.set(Forge.CARVED.get(),marks.byIndex().get(i));
            }
            out.add(stack);
        }
        return List.copyOf(out);
    }
    private static List<Plan> recut(List<ItemStack> laid) {
        var vessel=laid.getFirst();
        var part=laid.getLast();
        if (part.has(Jewelry.SET_GEM.get())) return List.of();
        var copy=vessel.copy();
        var tool=ToolStack.from(copy);
        var types=ToolPartsHook.parts(tool.getDefinition());
        int index=types.indexOf(part.getItem());
        if (index<0 || index>=tool.getMaterials().size() || tool.isBroken()) return List.of();
        var material=IMaterialItem.getMaterialFromStack(part);
        if (!types.get(index).canUseMaterial(material.getId())) return List.of();
        var old=cuts(vessel).get(index);
        if (ItemStack.isSameItemSameComponents(part,old)) return List.of();
        tool.replaceMaterial(index,material);
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            com.cybersicilian.exile_tinkers.forge.PartGrades.swap(tool,index,part);
            tool.rebuildStats();
        }
        tool.updateStack(copy);
        if (part.is(Vessels.FOCUS_CRYSTAL.get())) {
            copy.remove(ShardBath.DOPED.get());
            ShardBath.carry(part,copy);
        }
        WandFittings.write(copy,WandFittings.read(vessel).orElseThrow());
        var marks=new HashMap<>(vessel.getOrDefault(Forge.PART_MARKS.get(),new Carved.Parts(Map.of())).byIndex());
        marks.remove(index);
        if (part.has(Forge.CARVED.get())) marks.put(index,part.get(Forge.CARVED.get()));
        if (marks.isEmpty()) copy.remove(Forge.PART_MARKS.get());
        else copy.set(Forge.PART_MARKS.get(),new Carved.Parts(marks));
        return List.of(new Joint("replace_cut_"+index,laid,copy,old,null));
    }

    record Joint(String key,List<ItemStack> ordered,ItemStack result,ItemStack returned,Part seat) implements Plan {
        Joint { ordered=List.copyOf(ordered); }
        @Override public ResourceLocation id() { return ExileTinkers.id("wand/"+key); }
        @Override public Item output() { return result.getItem(); }
        @Override public ItemStack build() { return result.copy(); }
        @Override public ItemStack finish(ForgeQuality grade) { return build(); }
        @Override public List<ItemStack> byproducts() { return returned.isEmpty()?List.of():List.of(returned.copy()); }
        @Override public boolean trains() { return !vessel(result); }
        @Override public Skill skill() { return Skill.ARCANA; }
        @Override public boolean maySeat(ServerPlayer maker) {
            if (seat!=null && !maker.isCreative()) {
                if (Acts.of(maker)<seat.act) {
                    Cue.no(maker,Why.UNSKILLED);
                    return false;
                }
                if (seat.rank!=null && !CircleGate.mayWrite(maker,seat.rank.circle)) return false;
            }
            if (!vessel(result)) return true;
            // Returning parts from an emptied wand must stay possible after a change of owner or progression.
            if (key.startsWith("lift_") && seat==null
                    && com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.cards(result).isEmpty()) return true;
            var school=ShardBath.school(result);
            if (school.isPresent() && !CircleGate.mayBind(maker,school.get())) return false;
            return WandCheck.refit(maker,result).accept(maker);
        }
    }
}
