package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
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

/** Headless checks for Afflictions prefabs and beast-form fur armour (#3310). */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class AfflictionGearGameTest {
    private AfflictionGearGameTest() {}

    @GameTest(template = "empty")
    public static void hunterPrefabsAndBeastFurWork(GameTestHelper h) {
        Item stakeItem = BuiltInRegistries.ITEM.get(ExileTinkers.id("hunters_stake"));
        Item heartItem = BuiltInRegistries.ITEM.get(ExileTinkers.id("heartseeker"));
        Item coatItem = BuiltInRegistries.ITEM.get(ExileTinkers.id("hunters_coat"));
        Item furChestItem = BuiltInRegistries.ITEM.get(ExileTinkers.id("fur_chestplate"));

        h.assertTrue(stakeItem instanceof IModifiable, "hunters_stake registered as Tinkers tool");
        h.assertTrue(heartItem instanceof IModifiable, "heartseeker registered as Tinkers tool");
        h.assertTrue(coatItem instanceof IModifiable, "hunters_coat registered as Tinkers armour");
        h.assertTrue(furChestItem instanceof IModifiable, "fur_chestplate registered");

        ItemStack stake = ToolBuildHandler.buildItemFromMaterials((IModifiable) stakeItem,
                new MaterialNBT(List.of(mat("tconstruct:iron"), mat("tconstruct:wood"))));
        h.assertTrue(ToolStack.from(stake).getModifierLevel(AfflictionGear.STAKE_FINISHER) > 0,
                "hunters_stake born with stake_finisher");

        ItemStack heart = ToolBuildHandler.buildItemFromMaterials((IModifiable) heartItem,
                new MaterialNBT(List.of(mat("tconstruct:iron"), mat("tconstruct:wood"), mat("tconstruct:string"))));
        h.assertTrue(ToolStack.from(heart).getModifierLevel(AfflictionGear.BLOOD_CHARGED) > 0,
                "heartseeker born with blood_charged");

        ItemStack coat = ToolBuildHandler.buildItemFromMaterials((IModifiable) coatItem,
                new MaterialNBT(List.of(mat("tconstruct:iron"), mat("tconstruct:leather"))));
        h.assertTrue(ToolStack.from(coat).getModifierLevel(AfflictionGear.BITE_PROOF) > 0,
                "hunters_coat born with bite_proof");

        // Heartseeker charges on vampire feeding and spends full charge on hit.
        ServerPlayer vamp = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "heartseeker-test"));
        vamp.setItemInHand(InteractionHand.MAIN_HAND, heart);
        AfflictionGear.onVampireFed(vamp);
        h.assertTrue(AfflictionGear.bloodCharge(heart) == AfflictionGear.FEED_CHARGE,
                "vampire feed charges heartseeker");
        AfflictionGear.onVampireFed(vamp);
        h.assertTrue(AfflictionGear.bloodCharge(heart) == AfflictionGear.MAX_CHARGE,
                "two feeds fill heartseeker");

        // Hunter's Coat makes wearer bite-proof.
        ServerPlayer hunter = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "coat-test"));
        hunter.setItemSlot(EquipmentSlot.CHEST, coat);
        h.assertTrue(AfflictionGear.isBiteProof(hunter), "wearing hunters_coat is bite-proof");

        // Fur chestplate carries beast_form_armor tag and restores from inventory when stripped on transform.
        ItemStack fur = ToolBuildHandler.buildItemFromMaterials((IModifiable) furChestItem,
                new MaterialNBT(List.of(mat("tconstruct:leather"), mat("tconstruct:leather"))));
        h.assertTrue(fur.is(AfflictionGear.BEAST_FORM_ARMOR), "fur_chestplate carries #exile_tinkers:beast_form_armor");
        ServerPlayer wolf = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "wolf-fur-test"));
        Map<EquipmentSlot, ItemStack> expected = new EnumMap<>(EquipmentSlot.class);
        expected.put(EquipmentSlot.CHEST, fur.copy());
        var at = h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        wolf.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        ItemEntity dropped = new ItemEntity(h.getLevel(), wolf.getX(), wolf.getY(), wolf.getZ(), fur.copy());
        dropped.setPickUpDelay(100);
        dropped.setTarget(hunter.getUUID());
        h.assertTrue(h.getLevel().addFreshEntity(dropped), "placed another player's matching armour");
        try {
            AfflictionGear.restoreStrippedFur(wolf, expected);
            h.assertTrue(wolf.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && dropped.isAlive()
                    && ItemStack.isSameItemSameComponents(dropped.getItem(), fur), "another player's drop stays put");
        } finally {
            dropped.discard();
        }
        wolf.getInventory().items.set(0, fur.copy());
        AfflictionGear.restoreStrippedFur(wolf, expected);
        h.assertTrue(wolf.getItemBySlot(EquipmentSlot.CHEST).is(furChestItem),
                "stripped fur_chestplate re-equips in beast form");
        h.succeed();
    }

    private static MaterialVariant mat(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
