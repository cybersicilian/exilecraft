package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** The Undergarden's three metals carry their traits (#616); Shatter's rule holds with or without the mod. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class UndergardenTraitGameTest {
    private UndergardenTraitGameTest() {
    }

    @GameTest(template = "empty")
    public static void shatterBreaksOnlyWhatIsFrozen(GameTestHelper helper) {
        helper.assertTrue(ShatterModifier.shattered(4F, 0) == 4F, "no frost, no bonus");
        helper.assertTrue(ShatterModifier.shattered(4F, 20) == 6F, "frost on the target: half again");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void undergardenMetalsCarryTheirTraits(GameTestHelper helper) {
        if (!ModList.get().isLoaded("undergarden")) {
            helper.succeed();
            return;
        }
        check(helper, "exile_tinkers:froststeel", TinkersModifiers.SHATTER);
        check(helper, "exile_tinkers:utherium", TinkersModifiers.ROTBANE);
        check(helper, "exile_tinkers:forgotten", TinkersModifiers.HOMEGROUND);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, String head, ModifierId trait) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe"));
        var pick = ToolBuildHandler.buildItemFromMaterials((IModifiable) item, new MaterialNBT(List.of(
                MaterialVariant.of(MaterialVariantId.parse(head)), MaterialVariant.of(MaterialVariantId.parse("tconstruct:wood")),
                MaterialVariant.of(MaterialVariantId.parse("tconstruct:wood")))));
        helper.assertTrue(ToolStack.from(pick).getModifierLevel(trait) == 1, "a " + head + " head gives " + trait);
    }
}
