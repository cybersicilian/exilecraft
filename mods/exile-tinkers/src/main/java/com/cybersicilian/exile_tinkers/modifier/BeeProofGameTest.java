package com.cybersicilian.exile_tinkers.modifier;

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
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Bee-proof armour is a suit only when every piece is meshed, as Complicated Bees asks of its own apiarist set: three
 * meshed pieces and one bare one leave a gap (#935). The mixin that hands this answer to the bees needs Complicated
 * Bees on the runtime, so it is checked in the pack, not here.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class BeeProofGameTest {
    private static final GameProfile WEARER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-0000000b0935"), "bee_proof_test");

    private BeeProofGameTest() {
    }

    @GameTest(template = "empty")
    public static void onlyAWholeMeshedSetIsASuit(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), WEARER);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) player.setItemSlot(slot, ItemStack.EMPTY);
        }
        helper.assertFalse(BeeProof.suited(player), "no armour is no suit");

        player.setItemSlot(EquipmentSlot.HEAD, meshed(helper, "plate_helmet"));
        player.setItemSlot(EquipmentSlot.CHEST, meshed(helper, "plate_chestplate"));
        player.setItemSlot(EquipmentSlot.LEGS, meshed(helper, "plate_leggings"));
        ItemStack bareBoots = armour(helper, "plate_boots");
        player.setItemSlot(EquipmentSlot.FEET, bareBoots);
        helper.assertFalse(BeeProof.meshed(bareBoots), "bare boots carry no mesh");
        helper.assertFalse(BeeProof.suited(player), "three meshed pieces leave a gap at the boots");

        player.setItemSlot(EquipmentSlot.FEET, meshed(helper, "plate_boots"));
        helper.assertTrue(BeeProof.suited(player), "four meshed pieces are the suit");

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) player.setItemSlot(slot, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    private static ItemStack meshed(GameTestHelper helper, String piece) {
        ToolStack tool = ToolStack.from(armour(helper, piece));
        tool.addModifier(BeeProof.BEE_PROOF, 1);
        return tool.createStack();
    }

    private static ItemStack armour(GameTestHelper helper, String piece) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", piece));
        helper.assertTrue(item instanceof IModifiable, "Tinkers' " + piece);
        return ToolBuildHandler.buildItemRandomMaterials((IModifiable) item, helper.getLevel().random);
    }
}
