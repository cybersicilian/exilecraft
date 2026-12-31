package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.WandParts.*;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.VesselHolder;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.*;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import static com.cybersicilian.exile.rules.spellcraft.WandParts.Part.*;

@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WandFittingGameTest {
    private WandFittingGameTest() {}
    private static ItemStack build(boolean staff,String crystal) {
        var ids=List.of("exile_tinkers:"+crystal,"tconstruct:wood","tconstruct:string");
        var parts=ids.stream().map(m->MaterialVariant.of(MaterialVariantId.parse(m))).toList();
        return ToolBuildHandler.buildItemFromMaterials(staff?Vessels.STAFF.get():Vessels.WAND.get(),new MaterialNBT(parts));
    }
    private static List<Plan> candidates(GameTestHelper h,List<ItemStack> laid){
        return ToolPlans.plans(h.getLevel(),laid).stream().filter(p->p instanceof FittingPlans.Joint).toList();
    }
    private static Plan plan(GameTestHelper h,ItemStack vessel,Part next){
        var all=candidates(h,List.of(vessel,WandFittings.item(next)));
        h.assertTrue(all.size()==1,"one unambiguous plan for "+next);
        return all.getFirst();
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void exactBillsRejectMissingOrMarkedStock(GameTestHelper h){
        var ids=new HashSet<String>();
        for(Part part:Part.values()){
            var bill=WandFittings.bill(part);
            if(bill.stream().anyMatch(ItemStack::isEmpty)){
                h.assertTrue(part==WILLOW_SHAFT && !net.neoforged.fml.ModList.get().isLoaded("hexalia"),"missing stock for "+part);
                continue;
            }
            h.assertTrue(ids.add(WandFittings.materials(part).toString()),"ambiguous recipe");
            h.assertTrue(ToolPlans.canStart(bill.getFirst()),"missing stump entry");
            for(int i=1;i<bill.size();i++)
                h.assertTrue(ToolPlans.canLay(bill.get(i),bill.subList(0,i)),"cannot lay "+part+" at "+i);
            var recipes=candidates(h,bill);
            h.assertTrue(recipes.size()==1 && ItemStack.matches(recipes.getFirst().build(),WandFittings.item(part)),"bill "+part);
            var shortBill=bill.subList(0,bill.size()-1);
            h.assertTrue(candidates(h,shortBill).stream().noneMatch(p->p.output()==WandFittings.item(part).getItem()),"short bill");
            var named=bill.stream().map(ItemStack::copy).toList();
            named.getLast().set(DataComponents.CUSTOM_NAME,Component.literal("Keep"));
            h.assertTrue(candidates(h,named).isEmpty(),"named stock");
            h.assertTrue(bill.stream().allMatch(it->it.getCount()==1),"preview consumed a material");
        }
        h.succeed();
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void upgradeReturnsOnlyTheDisplacedPartAndKeepsTheDeck(GameTestHelper h){
        var old=build(false,"starglass");
        var prior=Vessels.stats(old,false);
        h.assertTrue(prior.equals(Vessels.cut(old,false)) && prior.crystal().capacity()==3,"legacy wand");
        h.assertTrue(Vessels.stats(build(true,"starglass"),true).crystal().capacity()==6,"legacy staff");
        var state=new DeckItems.State(1,4,12345);
        old.set(DeckItems.STATE.get(),state);
        var card=DeckItems.deckCard(com.cybersicilian.exile.rules.spellcraft.DeckCard.values()[0]);
        DeckRuntime.store(old,List.of(card));
        var original=old.copy();
        var first=plan(h,old,APPRENTICE_FOCUS);
        h.assertTrue(first.byproducts().isEmpty() && !first.trains(),"no free parts or repeat XP");
        var wand=first.build();
        h.assertTrue(!VesselHolder.inspect(old).checked() && VesselHolder.inspect(wand).checked(),"opt in after refit only");
        var only=candidates(h,List.of(wand,new ItemStack(Items.FLINT))).stream()
                .filter(recipe->recipe.id().getPath().startsWith("wand/lift_")).findFirst().orElseThrow();
        var lifted=ItemStack.parse(h.getLevel().registryAccess(),only.build().save(h.getLevel().registryAccess())).orElseThrow();
        h.assertTrue(VesselHolder.inspect(lifted).checked() && VesselHolder.inspect(lifted).build().parts().isEmpty(),
                "lost capacity enforcement on lifting last fitting");
        h.assertTrue(ItemStack.matches(only.byproducts().getFirst(),WandFittings.item(APPRENTICE_FOCUS)),"wrong lifted part");
        var upgrade=plan(h,wand,MAGE_FOCUS);
        var returned=upgrade.byproducts();
        h.assertTrue(returned.size()==1 && ItemStack.matches(returned.getFirst(),WandFittings.item(APPRENTICE_FOCUS)),"return old focus");
        var next=upgrade.build();
        h.assertTrue(ItemStack.matches(old,original) && WandFittings.has(wand,APPRENTICE_FOCUS),"preview altered originals");
        h.assertTrue(candidates(h,List.of(next,WandFittings.item(MAGE_FOCUS))).isEmpty(),"duplicate fitting");
        next=plan(h,next,MAGE_CONDUIT).build();
        next=plan(h,next,OAK_SHAFT).build();
        next=plan(h,next,STARGLASS_SOCKET).build();
        var saved=ItemStack.parse(h.getLevel().registryAccess(),next.save(h.getLevel().registryAccess())).orElseThrow();
        var frame=VesselHolder.inspect(saved);
        var cap=frame.limits();
        h.assertTrue(frame.valid() && cap.slots()==7 && cap.power()==5 && cap.complexity()==18,"upgraded limits");
        h.assertTrue(cap.schools().equals(prior.crystal().schools()) && frame.stats().shaft().spread()==.5f,"cut and trait");
        h.assertTrue(state.equals(saved.get(DeckItems.STATE.get())) && ItemStack.matches(DeckRuntime.cards(saved).getFirst(),card),"deck survives save");
        var lift=candidates(h,List.of(saved,new ItemStack(Items.FLINT)));
        h.assertTrue(lift.size()==4 && lift.stream().allMatch(p->p.byproducts().size()==1),"four possible lifts");
        h.succeed();
    }
    @GameTest(template="empty",batch="wand_fittings")
    public static void changingTheCutReturnsTheRealOriginalCrystal(GameTestHelper h){
        var wand=build(false,"starglass");
        var crystal=FittingPlans.cuts(wand).getFirst();
        var replacement=FittingPlans.cuts(build(false,"shardglass")).getFirst();
        var recipes=candidates(h,List.of(wand,replacement));
        h.assertTrue(recipes.size()==1,"replacement available");
        var selected=recipes.getFirst();
        h.assertTrue(ItemStack.matches(selected.byproducts().getFirst(),crystal),"lost original");
        h.assertTrue(ItemStack.matches(FittingPlans.cuts(selected.build()).getFirst(),replacement),"replacement not seated");
        h.assertTrue(Vessels.stats(selected.build(),false).crystal().capacity()==4,"new crystal changed capacity");
        h.assertTrue(Vessels.stats(wand,false).crystal().capacity()==3,"old wand changed in preview");
        h.succeed();
    }
}
