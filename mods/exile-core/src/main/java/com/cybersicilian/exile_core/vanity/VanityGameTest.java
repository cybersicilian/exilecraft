package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The inventory gains the vanity and dye slots without moving vanilla's; vanity shows over armour; a banner becomes a cloak. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VanityGameTest {
    private VanityGameTest() {}

    @GameTest(template = "empty")
    public static void theInventoryHasVanitySlotsAfterVanillas(GameTestHelper helper) {
        InventoryMenu menu = helper.makeMockPlayer(GameType.SURVIVAL).inventoryMenu;
        int vanilla = Vanity.OFFHAND_INDEX + 1;
        helper.assertTrue(menu.slots.size() == vanilla + VanityItems.SIZE, "menu has " + menu.slots.size() + " slots");
        for (int i = 0; i < vanilla; i++) helper.assertFalse(menu.slots.get(i) instanceof VanitySlot, "vanilla slot " + i + " kept");
        for (int i = vanilla; i < vanilla + VanityItems.PLACES; i++) helper.assertTrue(menu.slots.get(i) instanceof VanitySlot, "slot " + i + " is vanity");
        for (int i = vanilla + VanityItems.PLACES; i < menu.slots.size(); i++) helper.assertTrue(menu.slots.get(i) instanceof DyeSlot, "slot " + i + " is a dye slot");
        Slot offhand = menu.slots.get(Vanity.OFFHAND_INDEX);
        helper.assertTrue(offhand.x == Vanity.OFFHAND_X && offhand.y == Vanity.BOTTOM_Y, "offhand moved below the grid");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vanityIsShownOverArmourAndCapesOnlyOnTheBack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack worn = new ItemStack(Items.IRON_HELMET), look = new ItemStack(Items.LEATHER_HELMET);
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, worn) == worn, "no vanity shows the armour");
        player.getData(Vanity.ITEMS.get()).set(Place.HEAD.ordinal(), look);
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, worn) == look, "vanity head shown over the helmet");
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.MAINHAND, worn) == worn, "hands are not vanity");
        ItemStack cloak = CloakItem.of(DyeColor.RED);
        helper.assertTrue(Vanity.fits(Place.CAPE, cloak, player), "a cloak goes on the back");
        helper.assertFalse(Vanity.fits(Place.CAPE, look, player), "a helmet is not a cape");
        helper.assertFalse(Vanity.fits(Place.HEAD, cloak, player), "a cloak is not a hat");
        helper.assertFalse(Vanity.fits(Place.FEET, look, player), "a helmet is not boots");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBannerAndCordageMakeACloakOfItsDesign(GameTestHelper helper) {
        ItemStack banner = new ItemStack(Items.BLUE_BANNER);
        BannerPatternLayers patterns = new BannerPatternLayers.Builder()
                .add(helper.getLevel().registryAccess().holderOrThrow(BannerPatterns.CROSS), DyeColor.YELLOW).build();
        banner.set(DataComponents.BANNER_PATTERNS, patterns);
        CloakRecipe recipe = new CloakRecipe(CraftingBookCategory.EQUIPMENT);
        CraftingInput input = CraftingInput.of(2, 1, List.of(banner, new ItemStack(Items.STRING)));
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "banner + string matches");
        ItemStack cloak = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(cloak.is(Vanity.CLOAK.get()), "makes a cloak");
        helper.assertTrue(CloakItem.color(cloak) == DyeColor.BLUE, "cloak keeps the banner colour");
        helper.assertTrue(CloakItem.patterns(cloak).equals(patterns), "cloak keeps the banner pattern");
        CraftingInput twoCords = CraftingInput.of(3, 1, List.of(banner, new ItemStack(Items.STRING), new ItemStack(Items.STRING)));
        helper.assertFalse(recipe.matches(twoCords, helper.getLevel()), "exactly one cordage");
        helper.succeed();
    }
}
