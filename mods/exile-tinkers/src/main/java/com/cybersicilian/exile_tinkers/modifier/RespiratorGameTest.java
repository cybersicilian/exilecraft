package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.skills.SettlePerks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * A Tinkers helmet with the respirator set in it counts as a respirator against lung exposure; a bare helmet doesn't,
 * and the same filter on a chestplate doesn't either, since only the helmet covers the face (#935).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class RespiratorGameTest {
    private static final GameProfile WEARER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a935"), "respirator_test");

    private RespiratorGameTest() {
    }

    @GameTest(template = "empty")
    public static void aFilteredHelmetCountsAsARespirator(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), WEARER);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) player.setItemSlot(slot, ItemStack.EMPTY);
        }
        ItemStack helmet = armour(helper, "plate_helmet");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertFalse(SicknessSources.shielded(player, SicknessSources.RESPIRATORS), "a bare helmet is no mask");
        helper.assertFalse(SicknessSources.shielded(player, SettlePerks.DUST_MASKS), "a bare helmet admits dust");
        checkGasMask(helper, player, false, "a bare helmet admits gas");

        ToolStack fitted = ToolStack.from(helmet);
        fitted.addModifier(Respirator.RESPIRATOR, 1);
        player.setItemSlot(EquipmentSlot.HEAD, fitted.createStack());
        helper.assertTrue(SicknessSources.shielded(player, SicknessSources.RESPIRATORS), "the filter counts");
        helper.assertTrue(SicknessSources.shielded(player, SettlePerks.DUST_MASKS), "and against mining dust");
        checkGasMask(helper, player, true, "CBC recognizes the filtered helmet");
        helper.assertFalse(SicknessSources.shielded(player, SicknessSources.RADIATION_SHIELDING),
                "a filter is no lead");

        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        ToolStack plate = ToolStack.from(armour(helper, "plate_chestplate"));
        plate.addModifier(Respirator.RESPIRATOR, 1);
        player.setItemSlot(EquipmentSlot.CHEST, plate.createStack());
        helper.assertFalse(SicknessSources.shielded(player, SicknessSources.RESPIRATORS),
                "only the helmet covers the face");
        helper.assertFalse(SicknessSources.shielded(player, SettlePerks.DUST_MASKS), "the chestplate admits dust");
        checkGasMask(helper, player, false, "the chestplate admits gas");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        if (ModList.get().isLoaded("createbigcannons")) {
            var mask = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("createbigcannons", "gas_mask"));
            player.setItemSlot(EquipmentSlot.HEAD, mask.getDefaultInstance());
            checkGasMask(helper, player, true, "CBC still recognizes its own gas mask");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    /** Exercise CBC's actual gas check so missing registration fails the full-pack test. */
    private static void checkGasMask(GameTestHelper helper, ServerPlayer wearer, boolean expected, String message) {
        if (!ModList.get().isLoaded("createbigcannons")) return;
        try {
            var check = Class.forName(Respirator.GAS_MASK).getMethod("isWearingWorkingMask", LivingEntity.class);
            helper.assertTrue((boolean) check.invoke(null, wearer) == expected, message);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not check CBC gas protection", e);
        }
    }

    private static ItemStack armour(GameTestHelper helper, String piece) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", piece));
        helper.assertTrue(item instanceof IModifiable, "Tinkers' " + piece);
        return ToolBuildHandler.buildItemRandomMaterials((IModifiable) item, helper.getLevel().random);
    }
}
