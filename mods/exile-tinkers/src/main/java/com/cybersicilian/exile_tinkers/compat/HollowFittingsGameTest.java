package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.HollowFittings;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class HollowFittingsGameTest {
    private HollowFittingsGameTest() {}

    private static ToolStack armour(String id) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", id));
        List<MaterialVariant> parts = List.of(MaterialVariant.of(MaterialVariantId.parse("tconstruct:rose_gold")),
                MaterialVariant.of(MaterialVariantId.parse("tconstruct:leather")));
        return ToolStack.from(ToolBuildHandler.buildItemFromMaterials((IModifiable) item, new MaterialNBT(parts)));
    }

    @GameTest(template = "empty", batch = "hollow_fittings")
    public static void onlyAWornFittingCanAnswerAForce(GameTestHelper h) {
        ToolStack boots = armour("travelers_boots"), cap = armour("travelers_helmet");
        h.assertFalse(HollowFittings.soles(boots.createStack()), "unmodified boots have springs");
        h.assertFalse(HollowFittings.lined(cap.createStack()), "unmodified helmet has a lining");
        if (!ModList.get().isLoaded("exile_frontier")) {
            h.succeed();
            return;
        }
        boots.addModifier(HollowFittings.SOLES, 1);
        cap.addModifier(HollowFittings.LINING, 1);
        var player = MockPlayers.join(h, "star_smith");
        try {
            player.getInventory().clearContent();
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.parse("exile_frontier:tensium_ingot"))));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.parse("exile_frontier:pyrrhium_ore"))));
            h.assertFalse(FrontierCompat.springBoots(player) || FrontierCompat.heatLining(player),
                    "mere material names granted protection");
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, boots.createStack());
            player.setItemSlot(EquipmentSlot.MAINHAND, cap.createStack());
            h.assertFalse(FrontierCompat.springBoots(player) || FrontierCompat.heatLining(player),
                    "wrong slot or carried gear granted protection");
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.CHEST, cap.createStack());
            h.assertFalse(FrontierCompat.heatLining(player), "a lined helmet is not a chestplate");
            h.assertTrue(FrontierCompat.compare(player, cap.createStack(), "NONE", "GAIN"),
                    "a wrong slot counted as a second lining");
            h.assertTrue(FrontierCompat.compare(player, boots.createStack(), "GAIN", "NONE"),
                    "missing first pair of soles");
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, boots.createStack());
            player.setItemSlot(EquipmentSlot.HEAD, cap.createStack());
            h.assertTrue(FrontierCompat.springBoots(player) && FrontierCompat.heatLining(player),
                    "the smith's work did not reach the boss checks");
            h.assertTrue(FrontierCompat.protection(player, true, true, false, false),
                    "inspection did not combine fitted boots and lining with uncovered threats");
            var plain = armour("travelers_helmet").createStack();
            h.assertTrue(FrontierCompat.compare(player, plain, "NONE", "LOSE"), "last lining loss unreported");
            h.assertTrue(FrontierCompat.compare(player, cap.createStack(), "NONE", "KEEP"), "same coverage treated as a gain");
            h.assertTrue(FrontierCompat.compare(player, armour("travelers_boots").createStack(), "LOSE", "NONE"),
                    "last spring soles loss unreported");
            boots.addModifier(HollowFittings.LINING, 1);
            h.assertTrue(FrontierCompat.compare(player, boots.createStack(), "KEEP", "SPARE"), "two linings stacked");
            player.setItemSlot(EquipmentSlot.FEET, boots.createStack());
            h.assertTrue(FrontierCompat.heatLining(player), "both linings disappeared");
            h.assertTrue(FrontierCompat.protection(player, true, true, false, false),
                    "duplicate lining changed the inspection");
            h.assertTrue(FrontierCompat.compare(player, plain, "NONE", "KEEP"), "second lining did not preserve cover");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            h.assertTrue(FrontierCompat.heatLining(player), "the remaining lining stopped working");
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            h.assertFalse(FrontierCompat.heatLining(player) || FrontierCompat.springBoots(player), "ghost fitting");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
