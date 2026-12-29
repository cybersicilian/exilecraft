package com.cybersicilian.exile_core.accessory;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Combinations on a real level: matching, the host kept, parts flattened through a chain. Vanilla items stand in. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AccessoryGameTest {
    private static final ResourceLocation BOOTS = ResourceLocation.withDefaultNamespace("leather_boots");
    private static final ResourceLocation FEATHER = ResourceLocation.withDefaultNamespace("feather");
    private static final ResourceLocation STRING = ResourceLocation.withDefaultNamespace("string");
    private static final ResourceLocation FIRST = AccessoryRegistry.id("combo/test_first");
    private static final ResourceLocation SECOND = AccessoryRegistry.id("combo/test_second");

    private AccessoryGameTest() {}

    /** Every native exception must move to the equipment its own mod reads, even when the pool is unavailable. */
    @GameTest(template = "empty")
    public static void nativeWearablesShiftClickIntoTheirOwnEquipment(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var inv = player.getInventory();
        var menu = new ExileInventoryMenu(0, inv, List.of());
        helper.assertFalse(ArmorSlots.accepts(new ItemStack(Items.STONE)), "ordinary blocks stay out of equipment");
        var helmet = menu.slots.get(ExileInventoryMenu.ARMOR);
        helper.assertTrue(helmet.mayPlace(new ItemStack(Items.ZOMBIE_HEAD)), "disguise heads fit the helmet slot");
        helper.assertFalse(helmet.mayPlace(new ItemStack(Items.STONE)), "ordinary blocks stay out of the helmet slot");
        var gear = BuiltInRegistries.ITEM.getTag(ArmorSlots.WORN_AS_ARMOR).orElseThrow();
        for (var entry : gear) {
            ItemStack stack = new ItemStack(entry);
            var slot = player.getEquipmentSlotForItem(stack);
            helper.assertTrue(slot.isArmor(), "no native equipment slot for " + entry);
            inv.setItem(0, stack.copy());
            menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
            helper.assertTrue(inv.getItem(0).isEmpty() && ItemStack.matches(player.getItemBySlot(slot), stack),
                    "wear in " + slot + ": " + entry);
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void usingClothesReachesTheirOwnWearAction(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        int checked = 0;
        for (var entry : BuiltInRegistries.ITEM.getTag(Vanity.VANITY_ONLY).orElseThrow()) {
            if (!(entry.value() instanceof ClothesItem garment)) continue;
            ItemStack stack = new ItemStack(entry);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var event = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
            ArmorSlots.use(event);
            helper.assertTrue(!event.isCanceled() && Vanity.fits(garment.piece().place(), stack, player),
                    "use must reach the garment's vanity place: " + entry);
            checked++;
        }
        helper.assertTrue(checked > 0, "no clothes checked");
        helper.succeed();
    }

    private static CraftingInput grid(ItemStack... stacks) {
        return CraftingInput.of(2, 2, List.of(stacks));
    }

    @GameTest(template = "empty")
    public static void combinationsJoinAndChain(GameTestHelper helper) {
        var level = helper.getLevel();
        var first = new AccessoryComboRecipe(FIRST, List.of(BOOTS, FEATHER), List.of(Ingredient.of(Items.GOLD_NUGGET)));
        ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
        boots.setDamageValue(7);
        CraftingInput laid = grid(new ItemStack(Items.FEATHER), new ItemStack(Items.GOLD_NUGGET), boots, ItemStack.EMPTY);
        helper.assertTrue(first.matches(laid, level), "boots, feather and a nugget make the first combination");
        helper.assertFalse(first.matches(grid(new ItemStack(Items.FEATHER), boots, ItemStack.EMPTY, ItemStack.EMPTY), level),
                "no combination without its cost");
        helper.assertFalse(first.matches(grid(new ItemStack(Items.FEATHER), new ItemStack(Items.GOLD_NUGGET), boots,
                new ItemStack(Items.STICK)), level), "no combination with something extra laid out");

        ItemStack made = first.assemble(laid, level.registryAccess());
        Fused fused = made.get(AccessoryRegistry.FUSED.get());
        helper.assertTrue(made.is(Items.LEATHER_BOOTS) && made.getDamageValue() == 7, "the host keeps its item and wear");
        helper.assertTrue(fused != null && fused.combo().equals(FIRST) && fused.parts().size() == 1
                && fused.parts().get(0).is(Items.FEATHER), "the host holds the feather");
        helper.assertTrue(made.has(DataComponents.ITEM_NAME), "the result is named for its combination");
        helper.assertFalse(first.matches(grid(new ItemStack(Items.FEATHER), new ItemStack(Items.GOLD_NUGGET), made,
                ItemStack.EMPTY), level), "a combined accessory counts as its combination, not its item");

        var second = new AccessoryComboRecipe(SECOND, List.of(FIRST, STRING), List.of());
        CraftingInput chain = grid(new ItemStack(Items.STRING), made, ItemStack.EMPTY, ItemStack.EMPTY);
        helper.assertTrue(second.matches(chain, level), "a combination takes a combined accessory by its combination");
        helper.assertFalse(second.matches(grid(new ItemStack(Items.STRING), boots, ItemStack.EMPTY, ItemStack.EMPTY), level),
                "plain boots are not the first combination");
        ItemStack chained = second.assemble(chain, level.registryAccess());
        Fused flat = chained.get(AccessoryRegistry.FUSED.get());
        helper.assertTrue(flat != null && flat.combo().equals(SECOND)
                && flat.parts().stream().map(s -> s.getItem()).toList().equals(List.of(Items.FEATHER, Items.STRING)),
                "a chain holds the plain parts, flat: feather, then string");
        helper.assertTrue(Fused.plain(chained).get(AccessoryRegistry.FUSED.get()) == null
                && !Fused.plain(chained).has(DataComponents.ITEM_NAME), "plain() takes the combination off");
        helper.succeed();
    }
}
