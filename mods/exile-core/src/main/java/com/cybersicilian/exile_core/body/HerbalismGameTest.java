package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Herbalism.Herb;
import com.cybersicilian.exile.rules.body.Herbalism.Preparation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HerbalismGameTest {
    private HerbalismGameTest() {}

    @GameTest(template = "empty", batch = "herbal_medicine")
    public static void stationsAndIngredients(GameTestHelper t) {
        var stump = CraftingRegistry.STUMPS.get("oak").get().defaultBlockState();
        var fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
        var bench = AlchemyRegistry.BENCH.get().defaultBlockState();
        ItemStack water = new ItemStack(Items.POTION);
        water.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
        var tonic = new ItemStack(AlchemyRegistry.DRAUGHT.get());
        tonic.set(AlchemyRegistry.BREW.get(), new AlchemyComponents.Brew("draught", "water",
                List.of(new AlchemyComponents.BrewEffect("fever_tonic", 1, 1)), false, false, List.of(), 0, 0, 0L, 1));
        for (Herb h : Herb.values()) {
            ItemStack base = switch (h.form) {
                case TEA -> water;
                case POULTICE -> new ItemStack(BodyInit.BANDAGE.get());
                case SALVE -> new ItemStack(Items.HONEYCOMB);
                case TINCTURE -> new ItemStack(Items.HONEY_BOTTLE);
                case DRAUGHT -> tonic;
                default -> ItemStack.EMPTY;
            };
            var station = switch (h.form) {
                case TEA, SALVE -> fire;
                case TINCTURE, DRAUGHT -> bench;
                default -> stump;
            };
            t.assertTrue(HerbalMedicine.recipe(station, h, h.form.concentrated(), base) == h.form, h.id);
            if (h.form.concentrated()) t.assertTrue(HerbalMedicine.recipe(bench, h, false, base) == null, "dry first");
            if (h.form != Preparation.FRESH) {
                t.assertTrue(HerbalMedicine.recipe(fire, h, false, ItemStack.EMPTY) == Preparation.DRIED, "drying");
                t.assertTrue(HerbalMedicine.recipe(fire, h, true, ItemStack.EMPTY) == null, "cannot dry twice");
            }
            t.assertTrue(RemedyItem.herb(HerbalMedicine.stack(h, h.form).copy()) == h, "species");
        }
        t.assertTrue(HerbalPlants.raw(new ItemStack(Items.OXEYE_DAISY)) == null, "page alias is not medicine");
        t.assertTrue(HerbalMedicine.recipe(CraftingRegistry.PREP_TABLE.get().defaultBlockState(), Herb.GINGER, false,
                ItemStack.EMPTY) == null, "unrelated benches stay usable");
        t.assertTrue(HerbalMedicine.recipe(fire.setValue(CampfireBlock.LIT, false), Herb.MINT, false, water) == null, "cold");
        t.assertTrue(HerbalMedicine.recipe(bench, Herb.FOXGLOVE, true, water) == null, "tonic required");
        t.succeed();
    }

    @GameTest(template = "empty", batch = "herbal_medicine")
    public static void consentAndDoseBelongToPatient(GameTestHelper t) {
        var healer = SpellcraftTestKit.caster(t, "herb-surgeon");
        var patient = SpellcraftTestKit.caster(t, "herb-ally");
        var m = ExileBody.data(patient).medicine;
        m.restoreLoad(0);
        for (Herb h : Herb.values()) m.finish(h);
        ItemStack dose = HerbalMedicine.stack(Herb.MINT, Preparation.TEA).copyWithCount(2);
        var item = (RemedyItem) dose.getItem();
        patient.setShiftKeyDown(false);
        item.interactLivingEntity(dose, healer, patient, InteractionHand.MAIN_HAND);
        t.assertTrue(dose.getCount() == 2 && m.load() == 0, "no consent");
        patient.setShiftKeyDown(true);
        item.interactLivingEntity(dose, healer, patient, InteractionHand.MAIN_HAND);
        item.interactLivingEntity(dose, healer, patient, InteractionHand.MAIN_HAND);
        patient.setShiftKeyDown(false);
        t.assertTrue(dose.getCount() == 1 && m.active(Herb.MINT) && m.load() == 1, "one dose");
        t.assertTrue(healer.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "one empty bottle");
        t.assertTrue(!ExileBody.data(healer).medicine.active(Herb.MINT), "healer unaffected");
        var warm = HerbalMedicine.stack(Herb.CINDERBLOOM, Preparation.TEA);
        warm.getItem().finishUsingItem(warm, t.getLevel(), patient);
        t.assertTrue(!warm.isEmpty() && m.load() == 1, "hot and cold conflict");
        t.succeed();
    }
}
