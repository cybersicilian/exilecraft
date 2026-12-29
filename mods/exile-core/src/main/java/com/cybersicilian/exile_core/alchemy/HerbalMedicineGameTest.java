package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.BodyData;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HerbalMedicineGameTest {
    private HerbalMedicineGameTest() {}

    @GameTest(template = "empty", batch = "herbal_medicine")
    public static void treatmentFollowsThePatient(GameTestHelper h) {
        var healer = SpellcraftTestKit.caster(h, "herbalist");
        var patient = SpellcraftTestKit.caster(h, "herb-patient");
        var sick = ExileBody.data(patient).sicknesses();
        for (var illness : List.of(Sickness.INFECTION, Sickness.FOOD_POISONING, Sickness.LUNG_SICKNESS)) {
            sick.cure(illness.cure);
            var herb = AlchemyStock.remedy(illness);
            ItemStack doses = new ItemStack(herb, 3);
            herb.finishUsingItem(doses, h.getLevel(), patient);
            h.assertTrue(doses.getCount() == 3, "no dose while well");
            sick.sicken(illness, ExileBody.cfg());
            double before = sick.remaining(illness);
            herb.interactLivingEntity(doses, healer, patient, InteractionHand.MAIN_HAND);
            h.assertTrue(doses.getCount() == 2 && sick.remaining(illness) == before / 2, "one dose for a friend");
            var saved = new BodyData();
            var lookup = h.getLevel().registryAccess();
            saved.deserializeNBT(lookup, ExileBody.data(patient).serializeNBT(lookup));
            h.assertTrue(saved.sicknesses().relieved(illness) && saved.sicknesses().remaining(illness) == before / 2,
                    "a reload neither forgets nor reapplies the dose");
            herb.finishUsingItem(doses, h.getLevel(), patient);
            h.assertTrue(doses.getCount() == 2, "already treated");
            sick.cure(illness.cure);
            sick.sicken(illness, ExileBody.cfg());
            herb.finishUsingItem(doses, h.getLevel(), patient);
            h.assertTrue(doses.getCount() == 1 && sick.relieved(illness), "self treatment on a new bout");
            sick.cure(illness.cure);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "herbal_medicine")
    public static void clayCauldronMakesFeverTonic(GameTestHelper h) {
        var water = AlchemistCauldronBlock.CLAY.map(AlchemyTables.map("water").map());
        var pot = new AlchemyCauldron(water, AlchemyEffects.CFG, AlchemySkill.Brewer.of(1));
        for (String id : List.of("yarrow", "meadowsweet", "chime_lily")) {
            pot.add(AlchemyTables.ingredient(id), id.equals("yarrow") ? 0 : 1);
            for (int i = 0; i < 100 && pot.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
        }
        for (int i = 0; i < AlchemyEffects.CFG.heatPumps(); i++) pot.heat();
        h.assertTrue(pot.landings().size() == 1 && pot.landings().getFirst().nodeId().equals(DraughtVerbs.FEVER_TONIC),
                "the three field herbs brew fever tonic alone");
        var p = SpellcraftTestKit.caster(h, "tonic-patient");
        var sick = ExileBody.data(p).sicknesses();
        sick.sicken(Sickness.INFECTION, ExileBody.cfg());
        sick.sicken(Sickness.FOOD_POISONING, ExileBody.cfg());
        AlchemyEffects.applyOne(p, AlchemyTables.effect(DraughtVerbs.FEVER_TONIC), 1,
                AlchemyFinish.stats(List.of(), false), false, false);
        h.assertTrue(!sick.active(Sickness.INFECTION) && sick.active(Sickness.FOOD_POISONING),
                "only infection lifts");
        h.assertTrue(AlchemyEffects.level(p, DraughtVerbs.FEVER_TONIC) > 0, "the ward remains");
        AlchemyEffects.data(p).clearActive();
        sick.cure(Sickness.Cure.RESTORATIVE_FLASK);
        h.succeed();
    }
}
