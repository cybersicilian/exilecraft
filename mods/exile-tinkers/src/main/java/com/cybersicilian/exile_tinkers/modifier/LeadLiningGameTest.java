package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.RadiationGameTest;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * A lead-lined Tinkers chestplate counts as Resonance and radiation shielding; an unlined one doesn't (#828). A
 * fission dose through a stone wall lands whole on an unlined wearer and at a tenth on a lined one (#938; the source
 * is Core's stand-in for Oritech's fuel port, {@link RadiationGameTest#standIn}).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class LeadLiningGameTest {
    private static final GameProfile WEARER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a828"), "lead_lining_test");
    private static final GameProfile IRRADIATED =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000b938"), "lead_lining_dose_test");

    private LeadLiningGameTest() {
    }

    @GameTest(template = "empty")
    public static void aLeadLinedChestplateShieldsResonance(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), WEARER);
        ItemStack plate = chestplate(helper);
        player.setItemSlot(EquipmentSlot.CHEST, plate);
        helper.assertFalse(SicknessSources.shielded(player, SicknessSources.RESONANCE_SHIELDING), "unlined: no shield");

        ToolStack tool = ToolStack.from(plate);
        tool.addModifier(LeadLining.LEAD_LINED, 1);
        player.setItemSlot(EquipmentSlot.CHEST, tool.createStack());
        helper.assertTrue(SicknessSources.shielded(player, SicknessSources.RESONANCE_SHIELDING), "lined: shielded");
        helper.assertFalse(SicknessSources.shielded(player, SicknessSources.RESPIRATORS), "lead is no respirator");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void leadLiningCutsAFissionDoseToATenth(GameTestHelper helper) {
        Source s = RadiationGameTest.standIn(helper);
        ServerPlayer player = RadiationGameTest.stander(helper, IRRADIATED);
        double dose = RadiationGameTest.doseOf(helper, player, s, Blocks.STONE);
        helper.assertTrue(dose > 0, "the box radiates through the wall");

        ItemStack plate = chestplate(helper);
        player.setItemSlot(EquipmentSlot.CHEST, plate);
        RadiationGameTest.close(helper, taken(player, s, dose), dose, "unlined: the whole dose");
        ToolStack tool = ToolStack.from(plate);
        tool.addModifier(LeadLining.LEAD_LINED, 1);
        player.setItemSlot(EquipmentSlot.CHEST, tool.createStack());
        helper.assertTrue(SicknessSources.shielded(player, SicknessSources.RADIATION_SHIELDING), "lined: shielded");
        RadiationGameTest.close(helper, taken(player, s, dose), dose * (1 - s.protection()), "lined: a tenth");
        helper.assertTrue(s.protection() == 0.9, "the data's lining cuts nine tenths, got " + s.protection());
        helper.succeed();
    }

    /** The radiation sickness exposure one second of {@code dose} adds. */
    private static double taken(ServerPlayer player, Source s, double dose) {
        double before = ExileBody.data(player).sicknesses().exposure(Sickness.RADIATION_SICKNESS);
        SicknessSources.expose(player, s, dose);
        return ExileBody.data(player).sicknesses().exposure(Sickness.RADIATION_SICKNESS) - before;
    }

    private static ItemStack chestplate(GameTestHelper helper) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "plate_chestplate"));
        helper.assertTrue(item instanceof IModifiable, "Tinkers' plate chestplate");
        return ToolBuildHandler.buildItemRandomMaterials((IModifiable) item, helper.getLevel().random);
    }
}
