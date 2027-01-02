package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.larder.CellarDrink;
import com.cybersicilian.exile_core.food.larder.FermentCare;
import com.cybersicilian.exile_core.food.larder.LastFerment;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/** Work at a vessel or fill a standing order at a tavern counter. */
final class CellarActions {
    private CellarActions() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CellarDrink::drink);
        add("fermentation.skim", "an empty hand and a spoiling batch", "Rescue a spoiling stack before it rots. Each stack gains one extra day, once.",
                c -> c.h.isEmpty() && c.edit() && !FermentCare.skim(c.l,c.b,true).isEmpty(), c -> {
            var stack=FermentCare.skim(c.l,c.b,false);
            if (stack.isEmpty()) return false;
            c.p.setItemInHand(InteractionHand.MAIN_HAND,stack);
            return c.show(stack);
        });
        add("fermentation.cellar_sense", "a home or keg", "Use an empty hand at home to compare rooms and recipes. At a keg, hold a sample to find a suitable vessel.",
                c -> c.h.isEmpty() && com.cybersicilian.exile_core.house.Houses.inHome(c.p,c.p.blockPosition())
                        || c.block && c.l.getBlockEntity(c.b) instanceof LastFerment,
                c -> c.h.isEmpty() && FermentCare.rooms(c.p) || c.say(FermentCare.survey(c.p,c.b,c.h)));
        recipe("fermentation.blend", "two different wines or two keg drinks with distinct benefits", "Hold one in each hand at a keg or fermentation barrel. Spend both for one drink with both benefits.",
                c -> c.edit() && FermentCare.vessel(c.l,c.b) && CellarDrink.canBlend(c.h,c.o), CellarActions::blend);
        add("fermentation.house_style", "a tavern merchant and a drink you bottled", "Sell your own drink to start a daily order. Return empty-handed to ask which drink the keeper wants.",
                c -> TavernPerks.counter(c) && (CellarDrink.own(c.p,c.h) || c.h.isEmpty() && !order(c).isBlank()),
                CellarActions::supply);
    }

    private static boolean blend(PerkAction c) {
        ItemStack made=CellarDrink.blend(c.h,c.o);
        if (made.isEmpty()) return false;
        ItemStack vessel=c.o.getCraftingRemainingItem();
        if (vessel.isEmpty()) {
            String ns=BuiltInRegistries.ITEM.getKey(c.o.getItem()).getNamespace();
            String id=ns.equals("vinery") ? "vinery:wine_bottle" : "brewinandchewin:tankard";
            vessel=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }
        c.o.shrink(1);
        c.h.shrink(1);
        give(c.p,made);
        if (!vessel.isEmpty()) give(c.p,vessel.copy());
        return true;
    }

    private static String order(PerkAction c) {
        return state(c.mob).getString("cellarOrder."+Characters.id(c.p));
    }

    private static boolean supply(PerkAction c) {
        String requested=order(c);
        var id=ResourceLocation.tryParse(requested);
        var sample=id==null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (c.h.isEmpty() || !sample.isEmpty() && !c.h.is(sample.getItem())) {
            return !sample.isEmpty() && c.say("Standing order · "+sample.getHoverName().getString());
        }
        if (!CellarDrink.own(c.p,c.h) || active(c.mob,"cellarRestock") || !TavernPerks.counter(c)) return false;
        var sold=c.h.copyWithCount(1);
        boolean repeat=!sample.isEmpty();
        if (!FieldSociety.host.deal(c.p,c.mob,repeat ? "restockBrew" : "newBrew")) return false;
        state(c.mob).putString("cellarOrder."+Characters.id(c.p),BuiltInRegistries.ITEM.getKey(sold.getItem()).toString());
        start(c.mob,"cellarRestock",24000);
        return c.say("+"+Purse.format(repeat ? 3 : 2)+" · Bring more "+sold.getHoverName().getString()+" tomorrow");
    }
}
