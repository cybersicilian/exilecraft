package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.weather.Lightning;
import com.cybersicilian.exile_core.world.weather.SkyHooks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** An iron Tinkers chestplate draws storm lightning; a lightning-rod helmet makes the strike harmless (#876). */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ConductionGameTest {
    private static final GameProfile WEARER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a876"), "conduction_test");

    private ConductionGameTest() {
    }

    @GameTest(template = "empty")
    public static void ironTinkersGearConductsAndTheRodTakesTheStrike(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), WEARER);
        for (EquipmentSlot slot : EquipmentSlot.values()) player.setItemSlot(slot, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, build(helper, "plate_chestplate", "tconstruct:iron", "tconstruct:iron"));
        helper.assertTrue(SkyHooks.metalPieces(player) == 1, "the iron chestplate is one metal piece");
        helper.assertTrue(Lightning.check(SkyHooks.metalPieces(player), true, true, SkyHooks.carriesRod(player), 0.0)
                == Lightning.Outcome.STRUCK, "no rod: the strike hits");

        player.setItemSlot(EquipmentSlot.HEAD, build(helper, "travelers_helmet", "tconstruct:rose_gold", "tconstruct:leather"));
        helper.assertTrue(SkyHooks.metalPieces(player) == 2, "a rose-gold plated helmet is a second piece");
        ToolStack helmet = ToolStack.from(player.getItemBySlot(EquipmentSlot.HEAD));
        helmet.addModifier(Conduction.LIGHTNING_ROD, 1);
        player.setItemSlot(EquipmentSlot.HEAD, helmet.createStack());
        helper.assertTrue(SkyHooks.carriesRod(player), "the rod helmet is a rod");
        helper.assertTrue(Lightning.check(SkyHooks.metalPieces(player), true, true, SkyHooks.carriesRod(player), 0.0)
                == Lightning.Outcome.DRAWN, "with the rod the strike is drawn, harmless");
        helper.succeed();
    }

    private static ItemStack build(GameTestHelper helper, String tool, String... materials) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", tool));
        helper.assertTrue(item instanceof IModifiable, "Tinkers' " + tool);
        List<MaterialVariant> parts = Arrays.stream(materials).map(m -> MaterialVariant.of(MaterialVariantId.parse(m)))
                .toList();
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) item, new MaterialNBT(parts));
    }
}
