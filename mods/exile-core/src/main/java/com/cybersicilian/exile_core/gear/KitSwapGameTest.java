package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Kit swap at an armour stand (#2192, Curios loaded): armour, the shield slot and the vanity rows trade places both
 * ways, a piece the player can't wear where the stand keeps it stays on the stand, and two swaps put everything back,
 * nothing lost or made twice. Registered only with Curios ({@code compat/ExileCompat}; no {@code @GameTestHolder}).
 */
@PrefixGameTestTemplate(false)
public final class KitSwapGameTest {
    private KitSwapGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aStandTradesTheWholeKitBothWays(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("kit-swap".getBytes()), "kit-swap"));
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 2, 1));
        IDynamicStackHandler shield = CuriosApi.getCuriosInventory(player).flatMap(i -> i.getStacksHandler(Accessories.SHIELD))
                .orElseThrow().getStacks();
        VanityContainer vanity = new VanityContainer(player, () -> false);
        int dye = VanityItems.PLACES;   // the first row's dye

        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        shield.setStackInSlot(0, new ItemStack(Items.SHIELD));
        vanity.setItem(dye, new ItemStack(Items.RED_DYE));
        stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        // The stand keeps a stone where a dye goes: the player can't take it, so it stays.
        CompoundTag kit = new CompoundTag();
        kit.put(KitSwap.VANITY, KitSwap.write(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, new ItemStack(Items.STONE)), player.registryAccess()));
        stand.getPersistentData().put(KitSwap.KIT, kit);

        KitSwap.swap(player, stand);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
                && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "the stand's chestplate is worn, the helmet is off");
        helper.assertTrue(stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                && stand.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the helmet stands on the stand");
        helper.assertTrue(shield.getStackInSlot(0).isEmpty(), "the shield went to the stand");
        helper.assertTrue(vanity.getItem(dye).isEmpty() && vanity.getItem(dye + 1).isEmpty(), "the dye went, the stone stayed off");
        List<ItemStack> looks = KitSwap.read(stand.getPersistentData().getCompound(KitSwap.KIT)
                .getList(KitSwap.VANITY, net.minecraft.nbt.Tag.TAG_COMPOUND), player.registryAccess());
        helper.assertTrue(looks.get(dye).is(Items.RED_DYE) && looks.get(dye + 1).is(Items.STONE), "the stand keeps the dye and its stone");

        KitSwap.swap(player, stand);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                && stand.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "swapped back: the armour is as it was");
        helper.assertTrue(shield.getStackInSlot(0).is(Items.SHIELD) && shield.getStackInSlot(0).getCount() == 1, "one shield, back on");
        helper.assertTrue(vanity.getItem(dye).is(Items.RED_DYE) && vanity.getItem(dye).getCount() == 1, "one dye, back on");
        looks = KitSwap.read(stand.getPersistentData().getCompound(KitSwap.KIT)
                .getList(KitSwap.VANITY, net.minecraft.nbt.Tag.TAG_COMPOUND), player.registryAccess());
        helper.assertTrue(looks.get(dye).isEmpty() && looks.get(dye + 1).is(Items.STONE), "the stand has only its stone left");
        helper.succeed();
    }
}
