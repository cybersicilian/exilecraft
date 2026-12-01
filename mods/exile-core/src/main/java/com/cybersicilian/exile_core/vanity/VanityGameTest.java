package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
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

/**
 * The inventory gains the vanity and dye slots without moving vanilla's, and so does survival's; vanity shows over
 * armour; a banner becomes a cloak.
 */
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

    /**
     * Survival's inventory (#1564) carries the vanity and dye slots last, and shift-clicks them like vanilla's: a dye
     * from the hotbar to the first empty dye slot (the head's is taken, so the chest's), a cloak to the back, a
     * vanity-only cosmetic to its place (when the dev run has one: the tag's items come from other mods), and gear never
     * into a vanity place; out of a dye slot back to the bag.
     */
    @GameTest(template = "empty")
    public static void theSurvivalInventoryShiftClicksLooksAndDyes(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        VanityItems items = player.getData(Vanity.ITEMS.get());
        items.set(VanityItems.dyeIndex(Place.HEAD), new ItemStack(Items.BLUE_DYE));
        Inventory inv = player.getInventory();
        inv.setItem(0, new ItemStack(Items.RED_DYE, 3));
        inv.setItem(1, CloakItem.of(DyeColor.GREEN));
        inv.setItem(2, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        ExileInventoryMenu menu = new ExileInventoryMenu(0, inv, List.of());
        int first = menu.slots.size() - VanityItems.SIZE;
        helper.assertTrue(menu.slots.get(first) instanceof VanitySlot && menu.slots.get(menu.slots.size() - 1) instanceof DyeSlot,
                "the vanity and dye slots come last");

        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
        helper.assertTrue(items.dye(Place.CHEST).is(Items.RED_DYE) && items.dye(Place.CHEST).getCount() == 1, "one red dye in the chest row");
        helper.assertTrue(inv.getItem(0).getCount() == 2, "the rest stay in the hotbar");
        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR + 1);
        helper.assertTrue(Vanity.cape(player).is(Vanity.CLOAK.get()) && inv.getItem(1).isEmpty(), "the cloak went on the back");
        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR + 2);
        helper.assertTrue(items.get(Place.HEAD).isEmpty(), "a helmet never shift-clicks into the vanity head");
        BuiltInRegistries.ITEM.getTag(Vanity.VANITY_ONLY).flatMap(t -> t.stream().findFirst()).ifPresent(only -> {
            inv.setItem(3, new ItemStack(only));
            menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR + 3);
            helper.assertTrue(items.all().stream().anyMatch(s -> s.is(only)), "the vanity-only cosmetic went to its place");
        });

        Slot chest = menu.slots.stream().filter(s -> s instanceof DyeSlot d && d.row() == Place.CHEST).findFirst().orElseThrow();
        menu.quickMoveStack(player, chest.index);
        helper.assertTrue(items.dye(Place.CHEST).isEmpty() && inv.getItem(0).getCount() == 3, "the dye went back to the bag");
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
