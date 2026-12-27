package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/** Runtime data-load and material assembly gate for #3685. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WarrenChitinGameTest {
    private WarrenChitinGameTest() { }

    @GameTest(template = "empty")
    public static void bindingCarriesTrenchHunterOnlyWithWilderness(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_wilderness")) {
            h.succeed();
            return;
        }
        var tool = ToolStack.from(FightVerbsGameTest.build(h, "tconstruct:pickaxe", "tconstruct:iron",
                "exile_tinkers:warren_chitin", "tconstruct:wood"));
        var id = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "trench_hunter");
        h.assertTrue(tool.getModifierLevel(new ModifierId(id)) == 1,
                "Warren binding did not supply Trench Hunter");
        var prey = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_tinkers", "trench_prey"));
        h.assertTrue(EntityType.DROWNED.is(prey), "drowned is absent from trench prey");
        h.assertFalse(EntityType.PIG.is(prey), "unrelated animals must not be trench prey");
        h.succeed();
    }
}
